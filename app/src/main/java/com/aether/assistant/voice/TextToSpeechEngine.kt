package com.aether.assistant.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Call from the main thread. The completion callback also runs on the main thread. */
class TextToSpeechEngine(context: Context) {

    private val main = Handler(Looper.getMainLooper())
    private var ready: Boolean? = null
    private var pending: String? = null
    private var onDone: (() -> Unit)? = null
    private var currentId = 0
    private var rate = 1.0f
    private val tts: TextToSpeech

    init {
        tts = TextToSpeech(context.applicationContext) { status -> main.post { onInit(status) } }
    }

    private fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready == true) {
            tts.setLanguage(Locale.getDefault())
            tts.setSpeechRate(rate)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) = complete(utteranceId)

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = complete(utteranceId)
            })
        }
        pending?.let { pending = null; play(it) }
    }

    fun speak(text: String, completion: (() -> Unit)? = null) {
        onDone = completion
        currentId++
        if (ready == null) pending = text else play(text)
    }

    fun stop() {
        pending = null
        onDone = null
        currentId++
        tts.stop()
    }

    fun setSpeechRate(value: Float) {
        rate = value
        tts.setSpeechRate(value)
    }

    fun shutdown() {
        stop()
        tts.shutdown()
    }

    private fun play(text: String) {
        val id = currentId.toString()
        val result = if (ready == true) {
            tts.speak(text.take(TextToSpeech.getMaxSpeechInputLength()), TextToSpeech.QUEUE_FLUSH, null, id)
        } else TextToSpeech.ERROR
        if (result == TextToSpeech.ERROR) complete(id)
    }

    private fun complete(utteranceId: String?) {
        main.post {
            if (utteranceId == currentId.toString()) {
                val callback = onDone
                onDone = null
                callback?.invoke()
            }
        }
    }
}
