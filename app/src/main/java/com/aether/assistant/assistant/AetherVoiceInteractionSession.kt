package com.aether.assistant.assistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import com.aether.assistant.ui.AssistantOverlayActivity

/** Invoked by the assistant gesture. Shows the Compose sheet in an assistant-layer activity. */
class AetherVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {

    override fun onPrepareShow(args: Bundle?, showFlags: Int) {
        super.onPrepareShow(args, showFlags)
        setUiEnabled(false)
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val intent = Intent(context, AssistantOverlayActivity::class.java)
        try {
            startAssistantActivity(intent)
        } catch (e: RuntimeException) {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
