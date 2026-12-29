package com.aether.assistant.voice

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidSpeechToTextEngine(private val context: Context) : SpeechToTextEngine {

    private val _state = MutableStateFlow<SttState>(SttState.Idle)
    override val state: StateFlow<SttState> = _state.asStateFlow()

    private var recognizer: SpeechRecognizer? = null

    override fun startListening() {
        release()
        val component = externalRecognizer()
        if (component == null) {
            _state.value = SttState.Error("No speech recognition service is installed. Please install the Google app.")
            return
        }
        val created = SpeechRecognizer.createSpeechRecognizer(context, component)
        recognizer = created
        created.setRecognitionListener(listener)
        _state.value = SttState.Listening
        created.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        )
    }

    override fun stopListening() {
        recognizer?.stopListening()
    }

    override fun cancel() {
        release()
        _state.value = SttState.Idle
    }

    override fun destroy() = cancel()

    /** Never use our own stub service, even when Aether is the default assistant. */
    private fun externalRecognizer(): ComponentName? {
        val services = context.packageManager
            .queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
            .map { it.serviceInfo }
            .filter { it.packageName != context.packageName }
        val chosen = services.firstOrNull { it.packageName == "com.google.android.googlequicksearchbox" }
            ?: services.firstOrNull { it.packageName.startsWith("com.google.") }
            ?: services.firstOrNull()
        return chosen?.let { ComponentName(it.packageName, it.name) }
    }

    private fun release() {
        recognizer?.let {
            it.setRecognitionListener(null)
            it.cancel()
            it.destroy()
        }
        recognizer = null
    }

    private fun finish(result: SttState) {
        release()
        _state.value = result
    }

    private fun firstResult(bundle: Bundle?): String =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onEndOfSpeech() {
            _state.value = SttState.Processing
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = firstResult(partialResults)
            if (text.isNotBlank()) _state.value = SttState.Partial(text)
        }

        override fun onResults(results: Bundle?) {
            val text = firstResult(results)
            finish(if (text.isBlank()) SttState.Error("I didn't catch that.") else SttState.Final(text))
        }

        override fun onError(error: Int) {
            val message = when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is denied."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs a network connection."
                SpeechRecognizer.ERROR_AUDIO -> "The microphone could not record."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognition is busy. Try again."
                else -> "Speech recognition failed (code $error)."
            }
            finish(SttState.Error(message))
        }
    }
}
