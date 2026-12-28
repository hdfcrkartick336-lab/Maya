package com.example.maya.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional, user-enabled Accessibility Service for Maya.
 * Never reads or transmits data in the background; only inspects the active window
 * on explicit user request from the Vision & Apps screen.
 */
class MayaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Deliberately idle in the background to protect user privacy.
    }

    override fun onInterrupt() {
        // No continuous actions to interrupt.
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    fun captureVisibleNodeSummary(maxNodes: Int = 80): String {
        val root = rootInActiveWindow ?: return ""
        val lines = mutableListOf<String>()
        try {
            traverseNode(root, lines, maxNodes, 0)
        } finally {
            // Root managed by system on newer APIs
        }
        return lines.joinToString("\n")
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo?,
        out: MutableList<String>,
        maxNodes: Int,
        depth: Int
    ) {
        if (node == null || out.size >= maxNodes || depth > 12) return
        val label = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val clickable = if (node.isClickable) "[clickable]" else ""
        val editable = if (node.isEditable) "[input]" else ""
        val className = node.className?.toString()?.substringAfterLast('.').orEmpty()
        val value = label.ifEmpty { desc }
        if (value.isNotEmpty() || clickable.isNotEmpty() || editable.isNotEmpty()) {
            val indent = "  ".repeat(depth.coerceAtMost(6))
            out.add("$indent$className $clickable$editable: ${value.take(120)}".trimEnd())
        }
        for (i in 0 until node.childCount) {
            if (out.size >= maxNodes) break
            traverseNode(node.getChild(i), out, maxNodes, depth + 1)
        }
    }

    companion object {
        @Volatile
        var instance: MayaAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val target = ComponentName(context, MayaAccessibilityService::class.java)
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val componentName = ComponentName.unflattenFromString(splitter.next())
                if (componentName != null && componentName == target) {
                    return true
                }
            }
            return false
        }
    }
}
