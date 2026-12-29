package com.aether.assistant.ai

import com.google.gson.JsonArray
import com.google.gson.JsonObject

sealed interface ToolCall {
    data class SetAlarm(val hour: Int, val minute: Int, val label: String) : ToolCall
    data class OpenApp(val appName: String) : ToolCall
    data class ToggleFlashlight(val enabled: Boolean) : ToolCall
    data class DialNumber(val phoneNumber: String) : ToolCall
    data class SearchWeb(val query: String) : ToolCall
    data object GetDeviceTime : ToolCall
    data object ReadScreen : ToolCall
}

object ToolRegistry {

    private data class Param(val name: String, val type: String, val description: String)

    fun declarations(): JsonArray = JsonArray().apply {
        add(declare("set_alarm", "Set an alarm in the clock app.",
            Param("hour", "INTEGER", "Hour, 0-23"),
            Param("minute", "INTEGER", "Minute, 0-59"),
            Param("label", "STRING", "Short label, may be empty")))
        add(declare("open_app", "Open an installed app by its name.",
            Param("app_name", "STRING", "App name as shown on the phone")))
        add(declare("toggle_flashlight", "Turn the flashlight on or off.",
            Param("enabled", "BOOLEAN", "true for on")))
        add(declare("dial_number", "Open the dialer with a number filled in. The user presses call.",
            Param("phone_number", "STRING", "Phone number the user said")))
        add(declare("search_web", "Open a web search.",
            Param("query", "STRING", "Search words")))
        add(declare("get_device_time", "Get the current local date and time of the phone."))
        add(declare("read_screen", "Read visible text of the app behind the assistant. Use only when the user asks about or to summarize the screen."))
    }

    private fun declare(name: String, description: String, vararg params: Param) = JsonObject().apply {
        addProperty("name", name)
        addProperty("description", description)
        if (params.isNotEmpty()) {
            val properties = JsonObject()
            val required = JsonArray()
            params.forEach { p ->
                properties.add(p.name, JsonObject().apply {
                    addProperty("type", p.type)
                    addProperty("description", p.description)
                })
                required.add(p.name)
            }
            add("parameters", JsonObject().apply {
                addProperty("type", "OBJECT")
                add("properties", properties)
                add("required", required)
            })
        }
    }

    /** Returns null for an unknown tool or missing or wrong arguments. */
    fun parse(name: String, args: JsonObject): ToolCall? = runCatching {
        fun text(key: String) = args.get(key).asString
        when (name) {
            "set_alarm" -> ToolCall.SetAlarm(
                args.get("hour").asInt,
                args.get("minute").asInt,
                if (args.has("label")) text("label") else ""
            )
            "open_app" -> ToolCall.OpenApp(text("app_name"))
            "toggle_flashlight" -> ToolCall.ToggleFlashlight(args.get("enabled").asBoolean)
            "dial_number" -> ToolCall.DialNumber(text("phone_number"))
            "search_web" -> ToolCall.SearchWeb(text("query"))
            "get_device_time" -> ToolCall.GetDeviceTime
            "read_screen" -> ToolCall.ReadScreen
            else -> null
        }
    }.getOrNull()
}
