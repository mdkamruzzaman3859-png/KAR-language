package com.aether.assistant.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aether.assistant.ui.theme.AetherTheme

/** The bottom sheet shown by the assistant gesture. */
class AssistantOverlayActivity : ComponentActivity() {

    private val viewModel: AssistantViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AetherTheme {
                Sheet()
                ConfirmationDialog(viewModel)
            }
        }
        if (savedInstanceState == null) viewModel.beginSession()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.beginSession()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) finish()
    }

    @Composable
    private fun Sheet() {
        val state by viewModel.state.collectAsStateWithLifecycle()
        LaunchedEffect(state.shouldClose) { if (state.shouldClose) finish() }

        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(remember { MutableInteractionSource() }, indication = null) { finish() },
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    // Stops taps on the sheet from closing it.
                    .clickable(remember { MutableInteractionSource() }, indication = null) { },
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                tonalElevation = 3.dp
            ) {
                Column(
                    Modifier.navigationBarsPadding().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Waveform(state.listening)
                    Text(
                        when {
                            state.listening -> state.partial.ifEmpty { "Listening…" }
                            state.thinking -> "Thinking…"
                            else -> "Tap the button to speak"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (state.reply.isNotEmpty()) {
                        Text(state.reply, Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()))
                    }
                    state.drafts.lastOrNull()?.let { draft ->
                        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                            DraftCard(draft)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = {
                            if (state.listening) viewModel.stopListening() else viewModel.startListening()
                        }) { Text(if (state.listening) "Done" else "Speak") }
                        OutlinedButton(onClick = viewModel::interrupt) { Text("Interrupt") }
                        TextButton(onClick = { finish() }) { Text("Close") }
                    }
                    TextButton(onClick = {
                        startActivity(
                            Intent(this@AssistantOverlayActivity, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                        finish()
                    }) { Text("Open Aether settings") }
                }
            }
        }
    }

    @Composable
    private fun Waveform(active: Boolean) {
        val transition = rememberInfiniteTransition(label = "wave")
        Row(
            Modifier.height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(7) { index ->
                val level by transition.animateFloat(
                    initialValue = 0.2f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(350 + index * 60), RepeatMode.Reverse),
                    label = "bar"
                )
                Box(
                    Modifier
                        .width(6.dp)
                        .height((48 * if (active) level else 0.15f).dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                )
            }
        }
    }
}
