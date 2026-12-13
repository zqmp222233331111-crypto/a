package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.lang.ref.WeakReference

class MayaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Window tree queried on demand for responsive agent & cache automation
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instanceRef = null
        super.onDestroy()
    }

    /**
     * Produces a structured summary of currently visible interactive nodes, texts,
     * and center coordinates so the multi-step autonomous agent can decide exact actions.
     */
    fun dumpScreenSnapshot(): String {
        val root = rootInActiveWindow ?: return "No active screen window available."
        val activePkg = root.packageName?.toString().orEmpty()
        val items = mutableListOf<String>()
        val bounds = Rect()

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || items.size >= 45 || depth > 18) return
            val label = node.text?.toString()?.trim().takeUnless { it.isNullOrBlank() }
                ?: node.contentDescription?.toString()?.trim().takeUnless { it.isNullOrBlank() }
                ?: ""
            val clickable = node.isClickable
            val editable = node.isEditable
            if (label.isNotBlank() || clickable || editable) {
                node.getBoundsInScreen(bounds)
                if (bounds.width() > 0 && bounds.height() > 0) {
                    val cx = bounds.centerX()
                    val cy = bounds.centerY()
                    val tag = when {
                        editable -> "INPUT"
                        clickable -> "BTN"
                        else -> "TXT"
                    }
                    val safeLabel = label.replace("\n", " ").take(64)
                    if (safeLabel.isNotBlank() || editable) {
                        items.add("[$tag] \"$safeLabel\" @($cx,$cy)")
                    }
                }
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                traverse(child, depth + 1)
                @Suppress("DEPRECATION")
                child?.recycle()
            }
        }

        traverse(root, 0)
        return "Package: $activePkg\n" + if (items.isEmpty()) "No visible labels." else items.joinToString("\n")
    }

    fun tapNodeByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val normalized = query.trim().lowercase()
        val match = findNode(root) { node ->
            val t = node.text?.toString()?.lowercase().orEmpty()
            val d = node.contentDescription?.toString()?.lowercase().orEmpty()
            (t.contains(normalized) || d.contains(normalized))
        } ?: return false
        return clickNodeOrParent(match)
    }

    fun tapAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun typeText(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findNode(root) { it.isFocused && it.isEditable }
            ?: findNode(root) { it.isEditable }
            ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun scroll(direction: String): Boolean {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val startY: Float
        val endY: Float
        if (direction.equals("up", ignoreCase = true) || direction.equals("down", ignoreCase = true).not()) {
            // default swipe down to scroll content up
            startY = dm.heightPixels * 0.72f
            endY = dm.heightPixels * 0.28f
        } else {
            startY = dm.heightPixels * 0.75f
            endY = dm.heightPixels * 0.25f
        }
        val actualStart = if (direction.equals("up", ignoreCase = true)) dm.heightPixels * 0.30f else dm.heightPixels * 0.75f
        val actualEnd = if (direction.equals("up", ignoreCase = true)) dm.heightPixels * 0.75f else dm.heightPixels * 0.25f
        val path = Path().apply {
            moveTo(cx, actualStart)
            lineTo(cx, actualEnd)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 260L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun pressBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun pressHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun openNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    /**
     * Step 1 of App Info -> Storage: safely locates the "Storage & cache" / "Storage" row and taps it.
     */
    fun clickStorageRow(): Boolean {
        val root = rootInActiveWindow ?: return false
        val storageKeywords = listOf(
            "storage & cache", "storage and cache", "storage",
            "স্টোরেজ ও ক্যাশ", "স্টোরেজ", "মেমোরি",
            "स्टोरेज और कैश", "स्टोरेज", "मेमोरी"
        )
        val match = findNode(root) { node ->
            val t = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val d = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            storageKeywords.any { kw -> t == kw || t.startsWith(kw) || d.startsWith(kw) }
        } ?: return false
        return clickNodeOrParent(match)
    }

    /**
     * Step 2 of Storage screen: locates ONLY the "Clear cache" button and taps it.
     * HARD SAFETY GUARD: NEVER clicks any node containing "clear data", "clear storage",
     * "delete", or data-wipe wording in English, Bangla, or Hindi.
     */
    fun clickClearCacheSafe(): ClearCacheTapOutcome {
        val root = rootInActiveWindow ?: return ClearCacheTapOutcome.NOT_FOUND
        val forbiddenTerms = listOf(
            "clear data", "clear storage", "delete data", "erase", "manage space",
            "ডেটা মুছুন", "স্টোরেজ সাফ", "সমস্ত ডেটা",
            "डेटा साफ़", "डेटा हटाएं", "स्टोरेज साफ़"
        )
        val allowedCacheTerms = listOf(
            "clear cache",
            "ক্যাশ সাফ করুন", "ক্যাশ পরিষ্কার", "ক্যাশ মুছুন", "ক্যাশে মুছুন",
            "कैश साफ़ करें", "कैश साफ़", "कैश मिटाएं"
        )

        val candidate = findNode(root) { node ->
            val combined = "${node.text?.toString().orEmpty()} ${node.contentDescription?.toString().orEmpty()}"
                .trim().lowercase()
            if (combined.isBlank()) return@findNode false
            if (forbiddenTerms.any { it in combined }) return@findNode false
            allowedCacheTerms.any { it in combined }
        } ?: return ClearCacheTapOutcome.NOT_FOUND

        if (!candidate.isEnabled) {
            return ClearCacheTapOutcome.ALREADY_ZERO
        }
        return if (clickNodeOrParent(candidate)) {
            ClearCacheTapOutcome.CLICKED
        } else {
            ClearCacheTapOutcome.NOT_FOUND
        }
    }

    enum class ClearCacheTapOutcome { CLICKED, ALREADY_ZERO, NOT_FOUND }

    private fun clickNodeOrParent(node: AccessibilityNodeInfo): Boolean {
        var cur: AccessibilityNodeInfo? = node
        var hops = 0
        while (cur != null && hops < 6) {
            if (cur.isClickable && cur.isEnabled) {
                return cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            cur = cur.parent
            hops++
        }
        val rect = Rect()
        node.getBoundsInScreen(rect)
        return if (rect.width() > 0 && rect.height() > 0) {
            tapAt(rect.centerX().toFloat(), rect.centerY().toFloat())
        } else {
            false
        }
    }

    private fun findNode(
        root: AccessibilityNodeInfo,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 300) {
            val cur = queue.removeFirst()
            visited++
            if (predicate(cur)) return cur
            for (i in 0 until cur.childCount) {
                cur.getChild(i)?.let { queue.addLast(it) }
            }
        }
        return null
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<MayaAccessibilityService>? = null

        fun getInstance(): MayaAccessibilityService? = instanceRef?.get()
        fun isEnabled(): Boolean = instanceRef?.get() != null
    }
}
