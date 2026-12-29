package com.aether.assistant.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Item(val id: Long, val text: String, val isNote: Boolean, val due: String, val done: Boolean)

/** Tasks and notes, saved on the phone. One shared instance for the app and the overlay. */
class TaskStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("aether_tasks", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val _items = MutableStateFlow(load())
    val items = _items.asStateFlow()

    private fun load(): List<Item> = runCatching {
        val type = object : TypeToken<List<Item>>() {}.type
        gson.fromJson<List<Item>>(prefs.getString("items", "[]"), type)
    }.getOrNull().orEmpty()

    private fun save(list: List<Item>) {
        _items.value = list
        prefs.edit().putString("items", gson.toJson(list)).apply()
    }

    fun add(text: String, isNote: Boolean, due: String) {
        val id = maxOf(System.currentTimeMillis(), (_items.value.maxOfOrNull { it.id } ?: 0L) + 1)
        save(_items.value + Item(id, text, isNote, due, false))
    }

    fun setDone(id: Long, done: Boolean): Boolean {
        if (_items.value.none { it.id == id }) return false
        save(_items.value.map { if (it.id == id) it.copy(done = done) else it })
        return true
    }

    fun delete(id: Long) = save(_items.value.filterNot { it.id == id })

    fun asJson(): String = gson.toJson(_items.value)

    companion object {
        private var instance: TaskStore? = null

        fun get(context: Context): TaskStore =
            instance ?: TaskStore(context.applicationContext).also { instance = it }
    }
}
