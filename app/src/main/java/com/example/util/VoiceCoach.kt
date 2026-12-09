package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale
import kotlin.random.Random

/**
 * Bookworm-style encouraging voiceover coach powered by on-device Android TextToSpeech.
 * Gives instant spoken encouragement on word finds, combos, board clears, high scores,
 * and gentle playful feedback on invalid swipes.
 */
class VoiceCoach(context: Context) {

    @Volatile
    var isEnabled: Boolean = true
        set(value) {
            field = value
            if (!value) {
                stopSpeaking()
            }
        }

    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady: Boolean = false
    private var lastMistakeSpokenAtMs: Long = 0L

    private val streak1Phrases = listOf(
        "Good!",
        "Nice!",
        "Sweet!",
        "Got it!",
        "Well done!"
    )

    private val streak2Phrases = listOf(
        "Great!",
        "Awesome!",
        "Sharp eyes!",
        "Keep going!"
    )

    private val streak3Phrases = listOf(
        "Superb!",
        "Fantastic!",
        "Brilliant!",
        "You're on fire!"
    )

    private val megaPhrases = listOf(
        "Spectacular!",
        "Unbelievable!",
        "Magnificent!",
        "Word master!"
    )

    private val clearPhrases = listOf(
        "Level cleared! Awesome job!",
        "Board complete! Fantastic!",
        "Way to go! Next puzzle!"
    )

    private val mistakePhrases = listOf(
        "Oops!",
        "Not quite!",
        "Almost!",
        "Keep looking!",
        "Try again!"
    )

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val langResult = engine.setLanguage(Locale.US)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                        langResult == TextToSpeech.LANG_NOT_SUPPORTED
                    ) {
                        engine.setLanguage(Locale.getDefault())
                    }
                    // Cheerful Bookworm-like tone
                    engine.setPitch(1.12f)
                    engine.setSpeechRate(1.08f)
                    isReady = true
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status=$status")
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to initialize TextToSpeech", t)
        }
    }

    fun speakWordFound(word: String, streak: Int): String {
        val phrase = when {
            streak >= 5 || word.length >= 7 -> megaPhrases.random()
            streak >= 3 -> streak3Phrases.random()
            streak == 2 -> streak2Phrases.random()
            else -> streak1Phrases.random()
        }
        speak(phrase)
        return phrase
    }

    fun speakBoardCleared(): String {
        val phrase = clearPhrases.random()
        speak(phrase)
        return phrase
    }

    fun speakNewCategoryRecord() {
        speak("New high score! You're number one!")
    }

    fun speakFeverRush(): String {
        val phrase = "Fever rush! Triple points!"
        speak(phrase)
        return phrase
    }

    fun speakPowerTile(label: String): String {
        speak(label)
        return label
    }

    fun speakLuckyWord(): String {
        val phrase = "Lucky crown bonus!"
        speak(phrase)
        return phrase
    }

    fun speakMistake(): String {
        val phrase = mistakePhrases.random()
        val now = System.currentTimeMillis()
        // Cooldown prevents voice clutter if player rapidly mis-taps
        if (now - lastMistakeSpokenAtMs >= 1400L) {
            lastMistakeSpokenAtMs = now
            speak(phrase)
        }
        return phrase
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        isReady = false
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        }
        tts = null
    }

    private fun speak(text: String) {
        if (!isEnabled || !isReady) return
        try {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wr_voice_${Random.nextInt(10000)}")
        } catch (_: Throwable) {
            // Ignore TTS hardware errors
        }
    }

    private companion object {
        const val TAG = "VoiceCoach"
    }
}
