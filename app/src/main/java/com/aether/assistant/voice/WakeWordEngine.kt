package com.aether.assistant.voice

/**
 * Stub for hands-free activation. To add one, implement this with an offline engine
 * (sherpa-onnx or Vosk), then call AssistantViewModel.startListening() from
 * [onWakeWordDetected]. The UI and AI layers need no changes.
 *
 * An always-on microphone also needs a foreground service of type "microphone",
 * its permissions and a visible notification.
 */
interface WakeWordEngine {
    var onWakeWordDetected: (() -> Unit)?
    fun start()
    fun stop()
}
