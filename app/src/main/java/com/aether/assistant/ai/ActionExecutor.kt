package com.aether.assistant.ai

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import com.aether.assistant.accessibility.AetherAccessibilityService
import com.aether.assistant.data.TaskStore
import com.google.gson.JsonObject
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class ActionExecutor(
    private val context: Context,
    private val confirmSensitive: () -> Boolean,
    private val confirm: suspend (String) -> Boolean,
    private val onDraft: (String) -> Unit
) {
    private val tasks = TaskStore.get(context)

    /** True once an action has opened another screen. */
    var openedScreen = false

    suspend fun execute(call: ToolCall): String = try {
        when (call) {
            is ToolCall.SetAlarm -> setAlarm(call)
            is ToolCall.OpenApp -> openApp(call.appName)
            is ToolCall.ToggleFlashlight -> flashlight(call.enabled)
            is ToolCall.DialNumber -> dial(call.phoneNumber)
            is ToolCall.SearchWeb -> search(call.query)
            ToolCall.GetDeviceTime -> ok(
                "time" to ZonedDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, HH:mm z"))
            )
            ToolCall.ReadScreen -> readScreen()
            is ToolCall.OpenLink -> openLink(call.type, call.query.trim())
            is ToolCall.AddItem -> {
                if (call.text.isBlank()) error("There is nothing to save.")
                else {
                    tasks.add(call.text.trim(), call.isNote, call.due.trim())
                    ok("saved" to call.text)
                }
            }
            ToolCall.ListItems -> ok("items" to tasks.asJson())
            is ToolCall.SetDone ->
                if (tasks.setDone(call.id, call.done)) ok("updated" to call.id.toString())
                else error("That item was not found.")
            is ToolCall.DeleteItem -> deleteItem(call.id)
            is ToolCall.ShowDraft -> {
                onDraft(call.text)
                ok("shown" to "Draft with a Copy button")
            }
            is ToolCall.ShareText -> {
                onDraft(call.text)
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, call.text)
                start(Intent.createChooser(send, "Send with"))
                ok("share_screen" to "Opened. The user chooses the app and sends.")
            }
        }
    } catch (e: ActivityNotFoundException) {
        error("No app on this phone can do that.")
    } catch (e: SecurityException) {
        error("Android did not allow that action.")
    }

    private fun start(intent: Intent) {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        openedScreen = true
    }

    private fun setAlarm(call: ToolCall.SetAlarm): String {
        if (call.hour !in 0..23 || call.minute !in 0..59) return error("That is not a valid time.")
        start(
            Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, call.hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, call.minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, call.label)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        )
        return ok("alarm" to "%02d:%02d".format(call.hour, call.minute))
    }

    private fun openApp(name: String): String {
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }
        val wanted = normalize(name)
        if (wanted.isEmpty()) return error("Unknown app name.")
        val best = apps.map { it to score(wanted, normalize(it.first)) }.maxByOrNull { it.second }
        if (best == null || best.second < 0.6) return error("I couldn't find an app called $name.")
        val (label, packageName) = best.first
        val intent = pm.getLaunchIntentForPackage(packageName) ?: return error("$label can't be opened.")
        start(intent)
        return ok("opened" to label)
    }

    private fun normalize(value: String) = value.lowercase().filter { it.isLetterOrDigit() }

    private fun score(wanted: String, label: String): Double {
        if (label.isEmpty()) return 0.0
        if (label == wanted) return 1.0
        if (label.startsWith(wanted)) return 0.9
        if (wanted.length >= 3 && label.contains(wanted)) return 0.8
        return 1.0 - distance(wanted, label).toDouble() / maxOf(wanted.length, label.length)
    }

    private fun distance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }

    private fun flashlight(enabled: Boolean): String = try {
        val manager = context.getSystemService(CameraManager::class.java)
        val id = manager.cameraIdList.firstOrNull {
            val info = manager.getCameraCharacteristics(it)
            info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                info.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
        if (id == null) error("This phone has no flashlight.")
        else {
            manager.setTorchMode(id, enabled)
            ok("flashlight" to if (enabled) "on" else "off")
        }
    } catch (e: Exception) {
        error("The camera is busy or unavailable.")
    }

    private suspend fun dial(raw: String): String {
        val number = raw.filter { it.isDigit() || it in "+*#" }
        if (number.isEmpty()) return error("I need a phone number. Contact names are not supported yet.")
        if (confirmSensitive() && !confirm("Open the dialer for $number?")) return error("The user cancelled.")
        start(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
        return ok("dialer_opened" to number)
    }

    private fun search(query: String): String {
        try {
            start(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query))
        } catch (e: ActivityNotFoundException) {
            start(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
        }
        return ok("searched" to query)
    }

    private suspend fun deleteItem(id: Long): String {
        val item = tasks.items.value.firstOrNull { it.id == id } ?: return error("That item was not found.")
        if (confirmSensitive() && !confirm("Delete \"${item.text}\"?")) return error("The user cancelled.")
        tasks.delete(id)
        return ok("deleted" to item.text)
    }

    private fun openLink(type: String, query: String): String {
        val q = Uri.encode(query)
        val url = when (type.lowercase()) {
            "youtube" -> if (query.isEmpty()) "https://www.youtube.com/" else "https://www.youtube.com/results?search_query=$q"
            "tiktok" -> if (query.isEmpty()) "https://www.tiktok.com/" else "https://www.tiktok.com/search?q=$q"
            "maps" -> if (query.isEmpty()) "https://www.google.com/maps" else "https://www.google.com/maps/search/?api=1&query=$q"
            "gmail" -> return openApp("Gmail")
            "playstore" -> if (query.isEmpty()) "https://play.google.com/store" else "https://play.google.com/store/search?c=apps&q=$q"
            "facebook" -> "https://www.facebook.com/"
            "website" -> if (query.startsWith("https://")) query else "https://" + query.removePrefix("http://")
            else -> return error("I don't know that site.")
        }
        val uri = Uri.parse(url)
        if (uri.host.orEmpty().contains('.').not()) return error("That is not a valid web address.")
        start(Intent(Intent.ACTION_VIEW, uri))
        return ok("opened" to url)
    }

    /** Always asks first, because the screen text leaves the phone. */
    private suspend fun readScreen(): String {
        val service = AetherAccessibilityService.instance
            ?: return error("Screen reading is off. Turn it on in Accessibility settings.")
        if (!confirm("Send the text on your screen to Gemini?")) return error("The user cancelled.")
        val text = service.readVisibleText()
        return if (text.isBlank()) error("No readable text was found.") else ok("screen_text" to text)
    }

    private fun ok(vararg values: Pair<String, String>) = JsonObject().apply {
        addProperty("status", "ok")
        values.forEach { addProperty(it.first, it.second) }
    }.toString()

    private fun error(reason: String) = JsonObject().apply {
        addProperty("status", "error")
        addProperty("reason", reason)
    }.toString()
}
