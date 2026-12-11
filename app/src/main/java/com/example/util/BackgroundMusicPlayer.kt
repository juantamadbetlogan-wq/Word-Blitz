package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.GameMode
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class MusicTrack {
    HOME_CHILL,
    BLITZ_45S,
    TIME_2M_GROOVE,
    TIME_5M_FOCUS,
    SOLO_ZEN,
    MEGA_CASCADE,
    DAILY_CHAMPION;

    companion object {
        fun forGameMode(mode: GameMode): MusicTrack = when (mode) {
            GameMode.TIME_KILLER_45S -> BLITZ_45S
            GameMode.TIME_KILLER_2M -> TIME_2M_GROOVE
            GameMode.TIME_KILLER_5M -> TIME_5M_FOCUS
            GameMode.SOLO_CATEGORY -> SOLO_ZEN
            GameMode.MEGA_GRID -> MEGA_CASCADE
            GameMode.DAILY_CHALLENGE -> DAILY_CHAMPION
        }
    }
}

/**
 * Lightweight, zero-asset synthesized puzzle background music engine with distinct tracks
 * per game mode. Smoothly switches tracks whenever the active game mode changes, and pauses
 * automatically when backgrounded, muted, or showing an ad.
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

    @Volatile
    private var currentTrack: MusicTrack = MusicTrack.HOME_CHILL

    private var workerThread: Thread? = null
    private val lock = Any()
    private val trackCache = ConcurrentHashMap<MusicTrack, ShortArray>()

    fun setTrack(track: MusicTrack) {
        currentTrack = track
    }

    fun setTrackForMode(mode: GameMode) {
        currentTrack = MusicTrack.forGameMode(mode)
    }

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

    private fun getTrackPcm(track: MusicTrack): ShortArray {
        return trackCache.getOrPut(track) { synthesizeTrack(track) }
    }

    private fun runPlaybackLoop() {
        var track: AudioTrack? = null
        try {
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

            while (isPlayingLoop && !Thread.currentThread().isInterrupted) {
                val activeTrack = currentTrack
                val samples = getTrackPcm(activeTrack)
                if (samples.isEmpty()) break

                var index = 0
                while (isPlayingLoop && !Thread.currentThread().isInterrupted && activeTrack == currentTrack) {
                    val end = (index + CHUNK_SAMPLES).coerceAtMost(samples.size)
                    val count = end - index
                    val written = track.write(samples, index, count)
                    if (written < 0) break
                    index = if (end >= samples.size) 0 else end
                }

                if (activeTrack != currentTrack && isPlayingLoop) {
                    try {
                        track.pause()
                        track.flush()
                        track.play()
                    } catch (_: Throwable) {
                    }
                }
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

    private fun synthesizeTrack(track: MusicTrack): ShortArray {
        return when (track) {
            MusicTrack.HOME_CHILL -> synthesizeLoop(
                stepDurationSec = 0.44,
                harmonic2Weight = 0.16,
                harmonic3Weight = 0.04,
                arpDecayRate = 4.8,
                bassGain = 0.095,
                arpGain = 0.072,
                pulseEveryStep = false,
                pattern = listOf(
                    130.81 to 523.25, 130.81 to 659.25, 130.81 to 783.99, 130.81 to 987.77,
                    110.00 to 440.00, 110.00 to 523.25, 110.00 to 659.25, 110.00 to 783.99,
                    174.61 to 523.25, 174.61 to 659.25, 174.61 to 698.46, 174.61 to 880.00,
                    196.00 to 587.33, 196.00 to 659.25, 196.00 to 783.99, 196.00 to 659.25
                )
            )
            MusicTrack.BLITZ_45S -> synthesizeLoop(
                stepDurationSec = 0.195,
                harmonic2Weight = 0.28,
                harmonic3Weight = 0.18,
                arpDecayRate = 8.2,
                bassGain = 0.115,
                arpGain = 0.088,
                pulseEveryStep = true,
                pattern = listOf(
                    164.81 to 659.25, 164.81 to 783.99, 164.81 to 987.77, 164.81 to 1318.51,
                    146.83 to 587.33, 146.83 to 739.99, 146.83 to 880.00, 146.83 to 1174.66,
                    130.81 to 523.25, 130.81 to 659.25, 130.81 to 783.99, 130.81 to 1046.50,
                    146.83 to 587.33, 146.83 to 783.99, 146.83 to 987.77, 146.83 to 1174.66
                )
            )
            MusicTrack.TIME_2M_GROOVE -> synthesizeLoop(
                stepDurationSec = 0.24,
                harmonic2Weight = 0.24,
                harmonic3Weight = 0.08,
                arpDecayRate = 6.2,
                bassGain = 0.105,
                arpGain = 0.082,
                pulseEveryStep = true,
                pattern = listOf(
                    174.61 to 523.25, 174.61 to 698.46, 174.61 to 880.00, 174.61 to 1046.50,
                    146.83 to 587.33, 146.83 to 698.46, 146.83 to 880.00, 146.83 to 1174.66,
                    116.54 to 466.16, 116.54 to 587.33, 116.54 to 698.46, 116.54 to 932.33,
                    130.81 to 523.25, 130.81 to 659.25, 130.81 to 783.99, 130.81 to 987.77
                )
            )
            MusicTrack.TIME_5M_FOCUS -> synthesizeLoop(
                stepDurationSec = 0.34,
                harmonic2Weight = 0.14,
                harmonic3Weight = 0.05,
                arpDecayRate = 4.4,
                bassGain = 0.09,
                arpGain = 0.074,
                pulseEveryStep = false,
                pattern = listOf(
                    146.83 to 587.33, 146.83 to 698.46, 146.83 to 880.00, 146.83 to 1046.50,
                    130.81 to 523.25, 130.81 to 659.25, 130.81 to 783.99, 130.81 to 987.77,
                    116.54 to 466.16, 116.54 to 587.33, 116.54 to 698.46, 116.54 to 880.00,
                    130.81 to 523.25, 130.81 to 659.25, 130.81 to 783.99, 130.81 to 880.00
                )
            )
            MusicTrack.SOLO_ZEN -> synthesizeLoop(
                stepDurationSec = 0.56,
                harmonic2Weight = 0.10,
                harmonic3Weight = 0.02,
                arpDecayRate = 3.2,
                bassGain = 0.08,
                arpGain = 0.068,
                pulseEveryStep = false,
                pattern = listOf(
                    174.61 to 523.25, 174.61 to 659.25, 174.61 to 880.00, 174.61 to 1046.50,
                    196.00 to 587.33, 196.00 to 783.99, 196.00 to 987.77, 196.00 to 1174.66,
                    164.81 to 493.88, 164.81 to 659.25, 164.81 to 783.99, 164.81 to 987.77,
                    110.00 to 523.25, 110.00 to 659.25, 110.00 to 783.99, 110.00 to 880.00
                )
            )
            MusicTrack.MEGA_CASCADE -> synthesizeLoop(
                stepDurationSec = 0.22,
                harmonic2Weight = 0.30,
                harmonic3Weight = 0.14,
                arpDecayRate = 6.8,
                bassGain = 0.11,
                arpGain = 0.085,
                pulseEveryStep = true,
                pattern = listOf(
                    110.00 to 440.00, 110.00 to 523.25, 110.00 to 659.25, 110.00 to 880.00,
                    130.81 to 523.25, 130.81 to 659.25, 130.81 to 783.99, 130.81 to 1046.50,
                    146.83 to 587.33, 146.83 to 739.99, 146.83 to 880.00, 146.83 to 1174.66,
                    164.81 to 659.25, 164.81 to 783.99, 164.81 to 987.77, 164.81 to 1318.51
                )
            )
            MusicTrack.DAILY_CHAMPION -> synthesizeLoop(
                stepDurationSec = 0.28,
                harmonic2Weight = 0.26,
                harmonic3Weight = 0.10,
                arpDecayRate = 5.4,
                bassGain = 0.10,
                arpGain = 0.082,
                pulseEveryStep = false,
                pattern = listOf(
                    196.00 to 587.33, 196.00 to 783.99, 196.00 to 987.77, 196.00 to 1174.66,
                    146.83 to 587.33, 146.83 to 739.99, 146.83 to 880.00, 146.83 to 1174.66,
                    164.81 to 659.25, 164.81 to 783.99, 164.81 to 987.77, 164.81 to 1318.51,
                    130.81 to 523.25, 130.81 to 659.25, 130.81 to 783.99, 130.81 to 1046.50
                )
            )
        }
    }

    private fun synthesizeLoop(
        stepDurationSec: Double,
        harmonic2Weight: Double,
        harmonic3Weight: Double,
        arpDecayRate: Double,
        bassGain: Double,
        arpGain: Double,
        pulseEveryStep: Boolean,
        pattern: List<Pair<Double, Double>>
    ): ShortArray {
        val stepsPerBar = 4
        val totalSamples = (SAMPLE_RATE * pattern.size * stepDurationSec).toInt()
        val mix = DoubleArray(totalSamples)

        val samplesPerStep = (SAMPLE_RATE * stepDurationSec).toInt()
        pattern.forEachIndexed { stepIdx, (bassHz, arpHz) ->
            val startSample = stepIdx * samplesPerStep
            val isBarDownbeat = stepIdx % stepsPerBar == 0
            val noteLen = (samplesPerStep * 1.45).toInt()

            for (i in 0 until noteLen) {
                val target = (startSample + i) % totalSamples
                val t = i.toDouble() / SAMPLE_RATE
                val attack = (i / (SAMPLE_RATE * 0.010)).coerceIn(0.0, 1.0)
                val arpDecay = exp(-arpDecayRate * t)

                val mainWeight = 1.0 - harmonic2Weight - harmonic3Weight
                val arpWave = (
                    sin(2.0 * PI * arpHz * t) * mainWeight +
                        sin(4.0 * PI * arpHz * t) * harmonic2Weight +
                        sin(6.0 * PI * arpHz * t) * harmonic3Weight
                    ) * attack * arpDecay * arpGain

                val playBass = pulseEveryStep || (stepIdx % 2 == 0)
                val bassWave = if (playBass) {
                    val bassDecay = exp(-(if (pulseEveryStep) 3.4 else 2.2) * t)
                    sin(2.0 * PI * bassHz * t) * attack * bassDecay * (if (isBarDownbeat) bassGain else bassGain * 0.62)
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
