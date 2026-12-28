package com.example.maya.voice

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.util.Log
import com.example.maya.data.PreferredLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "MayaVoiceManager"
private const val UNMUTE_AFTER_READY_MS = 280L
private const val UNMUTE_SAFETY_MS = 1800L

class MayaVoiceManager(private val context: Context) : TextToSpeech.OnInitListener {

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mutedStreams = mutableSetOf<Int>()
    private val unmuteRunnable = Runnable { restoreMutedStreams() }

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "TTS initialization failed", e)
        }
    }

    /**
     * Temporarily mutes system/music/notification streams while Android SpeechRecognizer
     * emits its start/stop mic chimes, restoring only the streams we actually muted.
     */
    private fun muteRecognizerChimes() {
        val am = audioManager ?: return
        mainHandler.removeCallbacks(unmuteRunnable)
        val streams = intArrayOf(
            AudioManager.STREAM_MUSIC,
            AudioManager.STREAM_SYSTEM,
            AudioManager.STREAM_NOTIFICATION
        )
        for (stream in streams) {
            if (stream in mutedStreams) continue
            try {
                if (!am.isStreamMute(stream)) {
                    am.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, 0)
                    mutedStreams.add(stream)
                }
            } catch (e: SecurityException) {
                Log.d(TAG, "Cannot mute stream $stream due to DND policy")
            } catch (e: Exception) {
                Log.d(TAG, "Unable to mute stream $stream: ${e.message}")
            }
        }
        // Safety fallback so device audio is never left muted if callback never fires.
        mainHandler.postDelayed(unmuteRunnable, UNMUTE_SAFETY_MS)
    }

    private fun scheduleRestoreChimes(delayMs: Long = UNMUTE_AFTER_READY_MS) {
        mainHandler.removeCallbacks(unmuteRunnable)
        mainHandler.postDelayed(unmuteRunnable, delayMs)
    }

    private fun restoreMutedStreams() {
        mainHandler.removeCallbacks(unmuteRunnable)
        val am = audioManager ?: run {
            mutedStreams.clear()
            return
        }
        val iterator = mutedStreams.iterator()
        while (iterator.hasNext()) {
            val stream = iterator.next()
            try {
                am.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0)
            } catch (e: Exception) {
                Log.d(TAG, "Unable to unmute stream $stream: ${e.message}")
            } finally {
                iterator.remove()
            }
        }
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts?.setSpeechRate(0.98f)
            tts?.setPitch(1.06f)
        } else {
            Log.w(TAG, "TTS engine unavailable (status=$status)")
        }
    }

    fun speak(text: String, preferredLanguage: PreferredLanguage = PreferredLanguage.AUTO) {
        restoreMutedStreams()
        val engine = tts ?: return
        if (!ttsReady || text.isBlank()) return

        val detectedLocale = chooseLocale(text, preferredLanguage)
        try {
            val langResult = engine.setLanguage(detectedLocale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA ||
                langResult == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                engine.language = Locale.forLanguageTag("en-IN")
            } else {
                val bestVoice = engine.voices
                    ?.firstOrNull { voice ->
                        voice.locale.language == detectedLocale.language &&
                            (voice.name.contains("female", ignoreCase = true) ||
                                voice.name.contains("bn-in-x-bnf", ignoreCase = true) ||
                                voice.name.contains("hi-in-x-hia", ignoreCase = true))
                    }
                if (bestVoice != null) {
                    engine.voice = bestVoice
                }
            }
            val clean = text
                .replace(Regex("```[\\s\\S]*?```"), "Code block shared.")
                .replace(Regex("[*_#`]+"), "")
                .take(1200)
            _isSpeaking.value = true
            engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "maya_reply_${System.currentTimeMillis()}")
        } catch (e: Exception) {
            _isSpeaking.value = false
            Log.e(TAG, "TTS speak failed", e)
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        } finally {
            _isSpeaking.value = false
        }
    }

    private fun chooseLocale(text: String, pref: PreferredLanguage): Locale {
        if (pref != PreferredLanguage.AUTO) {
            return Locale.forLanguageTag(pref.localeTag)
        }
        val hasBengali = text.any { it in '\u0980'..'\u09FF' }
        val hasDevanagari = text.any { it in '\u0900'..'\u097F' }
        return when {
            hasBengali -> Locale.forLanguageTag("bn-IN")
            hasDevanagari -> Locale.forLanguageTag("hi-IN")
            else -> Locale.forLanguageTag("en-IN")
        }
    }

    fun startListening(
        preferredLanguage: PreferredLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition service is not available on this device.")
            return
        }
        stopSpeaking()
        destroyRecognizerOnly()

        try {
            // Silence the system mic start beep before invoking startListening().
            muteRecognizerChimes()

            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _partialTranscript.value = ""
                    scheduleRestoreChimes(UNMUTE_AFTER_READY_MS)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    // Mute briefly to suppress the end-of-speech chime too.
                    muteRecognizerChimes()
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _partialTranscript.value = ""
                    scheduleRestoreChimes(UNMUTE_AFTER_READY_MS)
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — try saying it again."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Network issue during speech recognition."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Microphone permission is required for voice commands."
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                        else -> "Voice input paused. Tap the mic to try again."
                    }
                    onError(msg)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _partialTranscript.value = ""
                    restoreMutedStreams()
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val heard = matches?.firstOrNull()?.trim().orEmpty()
                    if (heard.isNotEmpty()) {
                        onResult(heard)
                    } else {
                        onError("No speech detected. Please try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    _partialTranscript.value = matches?.firstOrNull().orEmpty()
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, preferredLanguage.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            restoreMutedStreams()
            Log.e(TAG, "SpeechRecognizer start failed", e)
            onError(e.localizedMessage ?: "Unable to start microphone.")
        }
    }

    private fun destroyRecognizerOnly() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
            _isListening.value = false
            _partialTranscript.value = ""
        }
    }

    fun stopListening() {
        muteRecognizerChimes()
        destroyRecognizerOnly()
        scheduleRestoreChimes(UNMUTE_AFTER_READY_MS)
    }

    fun release() {
        destroyRecognizerOnly()
        restoreMutedStreams()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        } finally {
            tts = null
            ttsReady = false
        }
    }
}
