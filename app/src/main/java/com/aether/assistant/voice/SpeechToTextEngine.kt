package com.aether.assistant.voice

import kotlinx.coroutines.flow.Flow

sealed interface SttState {
    data object Idle : SttState
    data object Listening : SttState
    data class Partial(val text: String) : SttState
    data object Processing : SttState
    data class Final(val text: String) : SttState
    data class Error(val message: String) : SttState
}

/** All methods must be called on the main thread. */
interface SpeechToTextEngine {
    val state: Flow<SttState>
    fun startListening()
    fun stopListening()
    fun cancel()
    fun destroy()
}
