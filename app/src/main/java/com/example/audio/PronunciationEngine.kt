package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class PronunciationEngine(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val usResult = engine.setLanguage(Locale.US)
                    if (usResult == TextToSpeech.LANG_MISSING_DATA || usResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        val ukResult = engine.setLanguage(Locale.UK)
                        if (ukResult == TextToSpeech.LANG_MISSING_DATA || ukResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                            _statusMessage.value = "系统暂未安装英语语音包，可继续进行认读与拼写练习"
                            _isReady.value = false
                            return@TextToSpeech
                        }
                    }
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _isSpeaking.value = false
                        }
                    })
                    _isReady.value = true
                } else {
                    _statusMessage.value = "语音引擎初始化未就绪"
                    _isReady.value = false
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "TextToSpeech unavailable", e)
            _statusMessage.value = "当前设备暂不支持语音朗读"
            _isReady.value = false
        }
    }

    fun speak(text: String, speechRatePercent: Int = 100) {
        val engine = tts ?: return
        if (!_isReady.value || text.isBlank()) return
        val rate = (speechRatePercent.coerceIn(50, 150)) / 100f
        engine.setSpeechRate(rate)
        engine.setPitch(1.02f)
        val utteranceId = UUID.randomUUID().toString()
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        } finally {
            _isSpeaking.value = false
        }
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        } finally {
            tts = null
            _isReady.value = false
            _isSpeaking.value = false
        }
    }

    private companion object {
        const val TAG = "PronunciationEngine"
    }
}
