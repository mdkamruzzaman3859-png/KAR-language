package com.aether.assistant.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aether.assistant.ai.ActionExecutor
import com.aether.assistant.ai.GeminiClient
import com.aether.assistant.ai.GeminiException
import com.aether.assistant.data.SecurePreferences
import com.aether.assistant.voice.AndroidSpeechToTextEngine
import com.aether.assistant.voice.SpeechToTextEngine
import com.aether.assistant.voice.SttState
import com.aether.assistant.voice.TextToSpeechEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantState(
    val listening: Boolean = false,
    val thinking: Boolean = false,
    val partial: String = "",
    val reply: String = "",
    val transcript: List<String> = emptyList(),
    val toolLog: List<String> = emptyList(),
    val confirmation: String? = null,
    val drafts: List<String> = emptyList(),
    val shouldClose: Boolean = false
)

class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    val preferences = SecurePreferences(application)
    private val stt: SpeechToTextEngine = AndroidSpeechToTextEngine(application)
    private val tts = TextToSpeechEngine(application)
    private val client = GeminiClient({ preferences.apiKey }, { preferences.modelId })
    private val _state = MutableStateFlow(AssistantState())
    val state = _state.asStateFlow()

    private val executor = ActionExecutor(
        application,
        { preferences.confirmSensitive },
        ::askConfirmation,
        { draft -> _state.update { it.copy(drafts = it.drafts + draft) } }
    )

    private var turn: Job? = null
    private var pendingConfirmation: CompletableDeferred<Boolean>? = null

    init {
        viewModelScope.launch {
            stt.state.collect { value ->
                when (value) {
                    SttState.Idle -> _state.update { it.copy(listening = false, partial = "") }
                    SttState.Listening -> _state.update { it.copy(listening = true, partial = "") }
                    is SttState.Partial -> _state.update { it.copy(partial = value.text) }
                    SttState.Processing -> Unit
                    is SttState.Final -> {
                        _state.update { it.copy(listening = false, partial = "") }
                        submit(value.text)
                    }
                    is SttState.Error -> {
                        _state.update { it.copy(listening = false, partial = "") }
                        say(value.message)
                    }
                }
            }
        }
    }

    /** Entry point for the overlay: report setup problems, otherwise listen. */
    fun beginSession() {
        _state.update { it.copy(shouldClose = false) }
        if (preferences.apiKey.isBlank()) say("Please add your Gemini API key in the Aether app first.")
        else startListening()
    }

    fun startListening() {
        interrupt()
        val granted = ContextCompat.checkSelfPermission(getApplication(), Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) stt.startListening()
        else say("Microphone permission is off. Turn it on in the Aether app.")
    }

    fun stopListening() = stt.stopListening()

    fun interrupt() {
        pendingConfirmation?.complete(false)
        turn?.cancel()
        tts.stop()
        stt.cancel()
        _state.update { it.copy(listening = false, thinking = false, partial = "", confirmation = null) }
    }

    fun submit(text: String) {
        if (text.isBlank()) return
        turn?.cancel()
        tts.stop()
        turn = viewModelScope.launch {
            executor.openedScreen = false
            _state.update {
                it.copy(thinking = true, reply = "", drafts = emptyList(), transcript = it.transcript + "You: $text", shouldClose = false)
            }
            val answer = try {
                client.send(text, executor) { line -> _state.update { it.copy(toolLog = it.toolLog + line) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GeminiException) {
                e.message ?: "Something went wrong."
            } catch (e: Exception) {
                "Something went wrong."
            }
            _state.update { it.copy(thinking = false) }
            val close = executor.openedScreen
            say(answer) { _state.update { it.copy(shouldClose = close) } }
        }
    }

    private fun say(message: String, after: () -> Unit = {}) {
        _state.update { it.copy(reply = message, transcript = it.transcript + "Aether: $message") }
        if (preferences.autoSpeak) {
            tts.setSpeechRate(preferences.speechRate)
            tts.speak(message, after)
        } else {
            viewModelScope.launch {
                delay(1500)
                after()
            }
        }
    }

    private suspend fun askConfirmation(question: String): Boolean {
        val answer = CompletableDeferred<Boolean>()
        pendingConfirmation = answer
        _state.update { it.copy(confirmation = question) }
        return try {
            answer.await()
        } finally {
            _state.update { it.copy(confirmation = null) }
        }
    }

    fun answerConfirmation(yes: Boolean) {
        pendingConfirmation?.complete(yes)
    }

    fun newConversation() {
        interrupt()
        client.reset()
        _state.value = AssistantState()
    }

    override fun onCleared() {
        stt.destroy()
        tts.shutdown()
    }
}
