package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.lang.ref.WeakReference

class MayaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // On-demand queries read rootInActiveWindow when requested by the user.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instanceRef.get() === this) {
            instanceRef.clear()
        }
        super.onDestroy()
    }

    fun readVisibleText(maxChars: Int = 1800): String {
        val root = rootInActiveWindow ?: return ""
        val builder = StringBuilder()
        collectNodeText(root, builder, maxChars)
        return builder.toString().trim()
    }

    private fun collectNodeText(node: AccessibilityNodeInfo?, out: StringBuilder, maxChars: Int) {
        if (node == null || out.length >= maxChars) return
        val label = node.text?.toString()?.trim().takeUnless { it.isNullOrBlank() }
            ?: node.contentDescription?.toString()?.trim().takeUnless { it.isNullOrBlank() }
        if (!label.isNullOrBlank()) {
            if (out.isNotEmpty()) out.append(" | ")
            out.append(label)
        }
        for (i in 0 until node.childCount) {
            if (out.length >= maxChars) break
            collectNodeText(node.getChild(i), out, maxChars)
        }
    }

    fun tapByText(query: String): Boolean {
        val clean = query.trim()
        if (clean.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(clean)
        for (node in matches) {
            var target: AccessibilityNodeInfo? = node
            while (target != null) {
                if (target.isClickable && target.isEnabled) {
                    return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                target = target.parent
            }
        }
        return false
    }

    fun scrollScreen(forward: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return findScrollableAndPerform(root, action)
    }

    private fun findScrollableAndPerform(node: AccessibilityNodeInfo?, action: Int): Boolean {
        if (node == null) return false
        if (node.isScrollable && node.performAction(action)) return true
        for (i in 0 until node.childCount) {
            if (findScrollableAndPerform(node.getChild(i), action)) return true
        }
        return false
    }

    fun performGlobalNavigation(target: String): Boolean {
        val key = target.trim().lowercase()
        val action = when {
            "home" in key -> GLOBAL_ACTION_HOME
            "back" in key -> GLOBAL_ACTION_BACK
            "recent" in key -> GLOBAL_ACTION_RECENTS
            "notif" in key -> GLOBAL_ACTION_NOTIFICATIONS
            "quick" in key -> GLOBAL_ACTION_QUICK_SETTINGS
            "lock" in key && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> GLOBAL_ACTION_LOCK_SCREEN
            "screenshot" in key && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> GLOBAL_ACTION_TAKE_SCREENSHOT
            else -> return false
        }
        return performGlobalAction(action)
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<MayaAccessibilityService?> = WeakReference(null)

        fun getInstance(): MayaAccessibilityService? = instanceRef.get()

        fun isEnabled(context: Context): Boolean {
            if (getInstance() != null) return true
            val expected = ComponentName(context, MayaAccessibilityService::class.java).flattenToString()
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
