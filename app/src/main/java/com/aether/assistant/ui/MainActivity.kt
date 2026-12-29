package com.aether.assistant.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextDecoration
import com.aether.assistant.data.TaskStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aether.assistant.accessibility.AetherAccessibilityService
import com.aether.assistant.data.SecurePreferences
import com.aether.assistant.ui.theme.AetherTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AssistantViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AetherTheme {
                Scaffold { padding ->
                    var tab by rememberSaveable {
                        mutableStateOf(if (viewModel.preferences.apiKey.isBlank()) 2 else 0)
                    }
                    Column(
                        Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Aether Assistant", style = MaterialTheme.typography.headlineSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Chat", "Tasks", "Settings").forEachIndexed { index, name ->
                                FilterChip(selected = tab == index, onClick = { tab = index }, label = { Text(name) })
                            }
                        }
                        when (tab) {
                            0 -> Chat()
                            1 -> Tasks()
                            else -> Column(
                                Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Permissions()
                                ApiSettings()
                            }
                        }
                    }
                }
                ConfirmationDialog(viewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.stopListening()
    }

    @Composable
    private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                content()
            }
        }
    }

    @Composable
    private fun Permissions() {
        fun micGranted() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

        var mic by remember { mutableStateOf(micGranted()) }
        var screen by remember { mutableStateOf(AetherAccessibilityService.instance != null) }
        LifecycleResumeEffect(Unit) {
            mic = micGranted()
            screen = AetherAccessibilityService.instance != null
            onPauseOrDispose { }
        }
        val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { mic = it }

        Section("Setup") {
            Text(if (mic) "✓ Microphone allowed" else "✗ Microphone needed")
            if (!mic) {
                Button(onClick = { request.launch(Manifest.permission.RECORD_AUDIO) }) { Text("Allow microphone") }
                TextButton(onClick = {
                    open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }) { Text("Denied before? Open app settings") }
            }
            Text("Contacts (optional): not used in this version, so it is not requested.")
            Text(if (screen) "✓ Screen reading on" else "Screen reading off (optional)")
            OutlinedButton(onClick = { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                Text("Accessibility settings")
            }
            Button(onClick = { open(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }) {
                Text("Set as default digital assistant")
            }
        }
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Open this from your phone's Settings app.", Toast.LENGTH_LONG).show()
        }
    }

    @Composable
    private fun ApiSettings() {
        val prefs: SecurePreferences = viewModel.preferences
        var key by remember { mutableStateOf("") }
        var hasKey by remember { mutableStateOf(prefs.apiKey.isNotBlank()) }
        var model by remember { mutableStateOf(prefs.modelId) }
        var confirm by remember { mutableStateOf(prefs.confirmSensitive) }
        var speak by remember { mutableStateOf(prefs.autoSpeak) }
        var rate by remember { mutableFloatStateOf(prefs.speechRate) }

        Section("Gemini API") {
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text(if (hasKey) "Key saved. Enter a new one to replace" else "API key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = key.isNotBlank(), onClick = {
                    prefs.apiKey = key
                    key = ""
                    hasKey = true
                }) { Text("Save key") }
                if (hasKey) TextButton(onClick = {
                    prefs.apiKey = ""
                    hasKey = false
                }) { Text("Delete key") }
            }
            SecurePreferences.SUGGESTED_MODELS.forEach { id ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = model == id, onClick = { model = id; prefs.modelId = id })
                    Text(id)
                }
            }
            OutlinedTextField(
                value = model,
                onValueChange = { model = it; prefs.modelId = it },
                label = { Text("Model ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Toggle("Confirm sensitive actions", confirm) { confirm = it; prefs.confirmSensitive = it }
            Toggle("Speak replies", speak) { speak = it; prefs.autoSpeak = it }
            Text("Voice speed: ${"%.1f".format(rate)}")
            Slider(
                value = rate,
                onValueChange = { rate = it },
                onValueChangeFinished = { prefs.speechRate = rate },
                valueRange = 0.5f..2.0f
            )
        }
    }

    @Composable
    private fun Toggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }

    @Composable
    private fun ColumnScope.Chat() {
        val state by viewModel.state.collectAsStateWithLifecycle()
        var typed by remember { mutableStateOf("") }
        val list = rememberLazyListState()
        LaunchedEffect(state.transcript.size, state.drafts.size) {
            val count = state.transcript.size + state.drafts.size
            if (count > 0) list.animateScrollToItem(count - 1)
        }

        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.transcript.isEmpty()) item {
                Text("Try: \"Add buy milk\", \"Search YouTube for Bangla songs\" or \"Write a prompt about my business\".")
            }
            items(state.transcript) { line ->
                val mine = line.startsWith("You: ")
                Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (mine) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(line.substringAfter(": "), Modifier.padding(12.dp))
                    }
                }
            }
            items(state.drafts) { DraftCard(it) }
        }
        if (state.listening) Text("Listening… ${state.partial}")
        if (state.thinking) Text("Thinking…")
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            label = { Text("Tell me what you need") },
            maxLines = 4,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (state.listening) viewModel.stopListening() else viewModel.startListening()
            }) { Text(if (state.listening) "Stop" else "Speak") }
            Button(enabled = typed.isNotBlank() && !state.thinking, onClick = {
                viewModel.submit(typed)
                typed = ""
            }) { Text("Send") }
            TextButton(onClick = viewModel::interrupt) { Text("Cancel") }
            TextButton(onClick = viewModel::newConversation) { Text("Clear") }
        }
    }

    @Composable
    private fun ColumnScope.Tasks() {
        val store = remember { TaskStore.get(this@MainActivity) }
        val saved by store.items.collectAsStateWithLifecycle()
        var text by remember { mutableStateOf("") }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("New task") },
                modifier = Modifier.weight(1f)
            )
            Button(enabled = text.isNotBlank(), onClick = {
                store.add(text.trim(), false, "")
                text = ""
            }) { Text("Add") }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (saved.isEmpty()) item { Text("Nothing yet.") }
            items(saved, key = { it.id }) { entry ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (entry.isNote) Text("📝 ", Modifier.padding(start = 12.dp))
                        else Checkbox(checked = entry.done, onCheckedChange = { store.setDone(entry.id, it) })
                        Column(Modifier.weight(1f)) {
                            Text(entry.text, textDecoration = if (entry.done) TextDecoration.LineThrough else null)
                            if (entry.due.isNotEmpty()) Text("Due: ${entry.due}", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = { store.delete(entry.id) }) { Text("Delete") }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmationDialog(viewModel: AssistantViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.confirmation?.let { question ->
        AlertDialog(
            onDismissRequest = { viewModel.answerConfirmation(false) },
            title = { Text("Please confirm") },
            text = { Text(question) },
            confirmButton = { TextButton(onClick = { viewModel.answerConfirmation(true) }) { Text("Yes") } },
            dismissButton = { TextButton(onClick = { viewModel.answerConfirmation(false) }) { Text("No") } }
        )
    }
}
