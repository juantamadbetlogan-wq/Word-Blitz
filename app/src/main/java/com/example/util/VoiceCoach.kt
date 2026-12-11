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
        "Ooh, shiny!",
        "Yum, word!",
        "Boom, got it!",
        "So quick!",
        "Nailed it!"
    )

    private val streak2Phrases = listOf(
        "Whoa, turbo!",
        "Cheeky swipe!",
        "Smarty pants!",
        "Zoom zoom!"
    )

    private val streak3Phrases = listOf(
        "Stop it, genius!",
        "Chipmunk power!",
        "Brain on fire!",
        "Whoa, unstoppable!"
    )

    private val megaPhrases = listOf(
        "Mega brain alert!",
        "Wait, are you a wizard?!",
        "Supersonic word ninja!",
        "Save some words for us!"
    )

    private val clearPhrases = listOf(
        "Boom! Board demolished!",
        "All gone! Next snacks please!",
        "Squeak squeak! Victory dance!"
    )

    private val mistakePhrases = listOf(
        "Whoopsy daisy!",
        "Bonk! Not a word!",
        "Nope, try again!",
        "Squeak! Almost!",
        "Haha, nice try!"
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
                    // High-pitched, zippy chipmunk-style comedy coach
                    engine.setPitch(CHIPMUNK_PITCH)
                    engine.setSpeechRate(CHIPMUNK_SPEECH_RATE)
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
        speak("Whoa! New number one! Look at you!")
    }

    fun speakFeverRush(): String {
        val phrase = "Fever rush! Triple points!"
        speak(phrase)
        return phrase
    }

    fun speakPowerTile(label: String): String {
        speak("Ooh! $label!")
        return label
    }

    fun speakLuckyWord(): String {
        val phrase = "Golden crown! Cha-ching!"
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
            tts?.setPitch(CHIPMUNK_PITCH)
            tts?.setSpeechRate(CHIPMUNK_SPEECH_RATE)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "wr_voice_${Random.nextInt(10000)}")
        } catch (_: Throwable) {
            // Ignore TTS hardware errors
        }
    }

    private companion object {
        const val TAG = "VoiceCoach"
        const val CHIPMUNK_PITCH = 1.88f
        const val CHIPMUNK_SPEECH_RATE = 1.28f
    }
}
