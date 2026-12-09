package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

class SoundEffects {
    @Volatile
    var isEnabled: Boolean = true

    private val executor = Executors.newSingleThreadExecutor()

    fun playSwipeTick() {
        if (!isEnabled) return
        playSequence(listOf(ToneStep(freqHz = 740.0, durationMs = 20, gain = 0.12)))
    }

    fun playWordFound(streak: Int) {
        if (!isEnabled) return
        val semitoneShift = (streak - 1).coerceIn(0, 7)
        val mult = 2.0.pow(semitoneShift / 12.0)
        playSequence(
            listOf(
                ToneStep(freqHz = 523.25 * mult, durationMs = 65, gain = 0.28),
                ToneStep(freqHz = 659.25 * mult, durationMs = 110, gain = 0.30)
            )
        )
    }

    fun playBoardCleared() {
        if (!isEnabled) return
        playSequence(
            listOf(
                ToneStep(523.25, 70, 0.28),
                ToneStep(659.25, 70, 0.28),
                ToneStep(783.99, 75, 0.30),
                ToneStep(1046.50, 170, 0.32)
            )
        )
    }

    fun playHint() {
        if (!isEnabled) return
        playSequence(
            listOf(
                ToneStep(783.99, 65, 0.24),
                ToneStep(987.77, 130, 0.26)
            )
        )
    }

    fun playInvalidSwipe() {
        if (!isEnabled) return
        playSequence(
            listOf(
                ToneStep(210.0, 55, 0.20),
                ToneStep(165.0, 80, 0.18)
            )
        )
    }

    fun playChallengeInvite() {
        if (!isEnabled) return
        playSequence(
            listOf(
                ToneStep(659.25, 90, 0.30),
                ToneStep(880.00, 150, 0.32),
                ToneStep(1174.66, 180, 0.30)
            )
        )
    }

    fun playCountdownTick() {
        if (!isEnabled) return
        playSequence(listOf(ToneStep(880.0, 35, 0.16)))
    }

    fun playPowerTileTriggered(isBlast: Boolean) {
        if (!isEnabled) return
        val steps = if (isBlast) {
            listOf(
                ToneStep(240.0, 55, 0.32),
                ToneStep(523.25, 65, 0.30),
                ToneStep(783.99, 75, 0.30),
                ToneStep(1174.66, 140, 0.32)
            )
        } else {
            listOf(
                ToneStep(659.25, 60, 0.28),
                ToneStep(987.77, 70, 0.30),
                ToneStep(1318.51, 130, 0.30)
            )
        }
        playSequence(steps)
    }

    fun playFeverActivated() {
        if (!isEnabled) return
        playSequence(
            listOf(
                ToneStep(523.25, 55, 0.28),
                ToneStep(659.25, 55, 0.28),
                ToneStep(783.99, 55, 0.30),
                ToneStep(1046.50, 70, 0.32),
                ToneStep(1318.51, 160, 0.34)
            )
        )
    }

    fun playRoundComplete(isWin: Boolean) {
        if (!isEnabled) return
        val notes = if (isWin) {
            listOf(
                ToneStep(523.25, 80, 0.28),
                ToneStep(659.25, 80, 0.28),
                ToneStep(783.99, 80, 0.30),
                ToneStep(1046.50, 220, 0.34)
            )
        } else {
            listOf(
                ToneStep(440.0, 90, 0.24),
                ToneStep(392.0, 110, 0.24),
                ToneStep(329.63, 180, 0.24)
            )
        }
        playSequence(notes)
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun playSequence(steps: List<ToneStep>) {
        if (!isEnabled || executor.isShutdown) return
        try {
            executor.execute {
                if (!isEnabled) return@execute
                playPcm(synthesizeSteps(steps))
            }
        } catch (_: Exception) {
            // Ignore executor rejection
        }
    }

    private fun synthesizeSteps(steps: List<ToneStep>): ShortArray {
        val totalSamples = steps.sumOf { (SAMPLE_RATE * it.durationMs) / 1000 }
        val buffer = ShortArray(totalSamples)
        var offset = 0

        for (step in steps) {
            val count = (SAMPLE_RATE * step.durationMs) / 1000
            val attackSamples = min(count / 8, (SAMPLE_RATE * 6) / 1000).coerceAtLeast(1)
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
                val decay = exp(-4.2 * (i.toDouble() / count.coerceAtLeast(1)))
                // Fundamental + subtle warm second harmonic
                val wave = sin(2.0 * PI * step.freqHz * t) * 0.85 +
                    sin(4.0 * PI * step.freqHz * t) * 0.15
                val sample = (wave * attack * decay * step.gain * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                buffer[offset + i] = sample.toShort()
            }
            offset += count
        }
        return buffer
    }

    private fun playPcm(samples: ShortArray) {
        if (samples.isEmpty()) return
        var track: AudioTrack? = null
        try {
            val byteSize = samples.size * 2
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(byteSize)

            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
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
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L) / SAMPLE_RATE + 25L
            Thread.sleep(sleepMs)
        } catch (_: Throwable) {
            // Safe no-op on audio hardware / test environments
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    private data class ToneStep(
        val freqHz: Double,
        val durationMs: Int,
        val gain: Double
    )

    private companion object {
        const val SAMPLE_RATE = 22050
    }
}
