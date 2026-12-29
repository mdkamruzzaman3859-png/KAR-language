package com.aether.assistant.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/** Off by default. Reads the screen only when readVisibleText() is called; it stores and logs nothing. */
class AetherAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    fun readVisibleText(): String {
        // While Aether's sheet is open, pick the app window behind it.
        val root = windows
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { it.root }
            .firstOrNull { it.packageName?.toString() != packageName }
            ?: rootInActiveWindow?.takeIf { it.packageName?.toString() != packageName }
            ?: return ""
        val out = StringBuilder()
        collect(root, out, 0)
        return out.toString().take(MAX_CHARS)
    }

    private fun collect(node: AccessibilityNodeInfo, out: StringBuilder, depth: Int) {
        if (depth > 40 || out.length >= MAX_CHARS || node.isPassword) return
        if (node.isVisibleToUser) {
            val text = node.text ?: node.contentDescription
            if (!text.isNullOrBlank()) out.appendLine(text)
        }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collect(it, out, depth + 1) }
        }
    }

    companion object {
        private const val MAX_CHARS = 4000

        var instance: AetherAccessibilityService? = null
            private set
    }
}
