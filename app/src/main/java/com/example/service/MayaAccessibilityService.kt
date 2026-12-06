package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max

class MayaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // On-demand queries read rootInActiveWindow when requested.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instanceRef.get() === this) {
            instanceRef.clear()
        }
        super.onDestroy()
    }

    fun getActivePackageName(): String =
        rootInActiveWindow?.packageName?.toString().orEmpty()

    fun readVisibleText(maxChars: Int = 2400): String {
        val root = rootInActiveWindow ?: return ""
        val builder = StringBuilder()
        val pkg = root.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            builder.append("[APP: ").append(pkg).append("]")
        }
        collectNodeText(root, builder, maxChars)
        return builder.toString().trim()
    }

    private fun collectNodeText(node: AccessibilityNodeInfo?, out: StringBuilder, maxChars: Int) {
        if (node == null || out.length >= maxChars) return
        val textLabel = node.text?.toString()?.trim().orEmpty()
        val descLabel = node.contentDescription?.toString()?.trim().orEmpty()
        val hintLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            node.hintText?.toString()?.trim().orEmpty()
        } else {
            ""
        }
        val mainLabel = textLabel.ifBlank { descLabel }.ifBlank { hintLabel }

        if (mainLabel.isNotBlank()) {
            if (out.isNotEmpty()) out.append(" | ")
            when {
                node.isEditable -> out.append("[INPUT: ").append(mainLabel).append("]")
                node.isClickable -> out.append("[BTN: ").append(mainLabel).append("]")
                else -> out.append(mainLabel)
            }
        } else if (node.isEditable) {
            if (out.isNotEmpty()) out.append(" | ")
            out.append("[INPUT: text box]")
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
        val node = findBestMatchingNode(root, clean) ?: return false

        var target: AccessibilityNodeInfo? = node
        while (target != null) {
            if (target.isClickable && target.isEnabled) {
                if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
            }
            target = target.parent
        }

        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            return dispatchTapGesture(rect.exactCenterX(), rect.exactCenterY())
        }
        return false
    }

    fun longPressByText(query: String): Boolean {
        val clean = query.trim()
        if (clean.isBlank()) return false
        val root = rootInActiveWindow ?: return false
        val node = findBestMatchingNode(root, clean) ?: return false

        var target: AccessibilityNodeInfo? = node
        while (target != null) {
            if (target.isLongClickable && target.isEnabled) {
                if (target.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)) {
                    return true
                }
            }
            target = target.parent
        }

        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            return dispatchTapGesture(rect.exactCenterX(), rect.exactCenterY(), durationMs = 680L)
        }
        return false
    }

    fun typeText(text: String, targetFieldHint: String = "", submit: Boolean = false): Boolean {
        val root = rootInActiveWindow ?: return false
        val editableNodes = mutableListOf<AccessibilityNodeInfo>()
        collectEditableNodes(root, editableNodes)

        val cleanHint = targetFieldHint.trim()
        val chosenNode = when {
            cleanHint.isNotBlank() -> editableNodes.firstOrNull { nodeMatchesQuery(it, cleanHint, exactOnly = true) }
                ?: editableNodes.firstOrNull { nodeMatchesQuery(it, cleanHint, exactOnly = false) }
            else -> root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }
                ?: editableNodes.firstOrNull { it.isFocused }
                ?: editableNodes.firstOrNull()
        } ?: return false

        chosenNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        chosenNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val setOk = chosenNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

        if (setOk && submit) {
            val imeDone = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                chosenNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            } else {
                false
            }
            if (!imeDone) {
                val submitLabels = listOf("Search", "Send", "Go", "Done", "Submit", "Next")
                for (lbl in submitLabels) {
                    if (tapByText(lbl)) break
                }
            }
        }
        return setOk
    }

    fun scrollScreen(forward: Boolean): Boolean {
        val gestureOk = swipeDirection(if (forward) "down" else "up")
        if (gestureOk) return true
        val root = rootInActiveWindow ?: return false
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        return findScrollableAndPerform(root, action)
    }

    fun swipeDirection(direction: String): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat().coerceAtLeast(300f)
        val h = dm.heightPixels.toFloat().coerceAtLeast(400f)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val key = direction.trim().lowercase()

        val (x1, y1, x2, y2) = when {
            "down" in key || "forward" in key -> listOf(cx, h * 0.72f, cx, h * 0.25f)
            "up" in key || "back" in key -> listOf(cx, h * 0.28f, cx, h * 0.75f)
            "left" in key -> listOf(w * 0.82f, cy, w * 0.18f, cy)
            "right" in key -> listOf(w * 0.18f, cy, w * 0.82f, cy)
            else -> return false
        }

        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 320L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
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

    fun captureScreenJpegBlocking(
        maxDim: Int = 680,
        quality: Int = 55,
        timeoutMs: Long = 2200L
    ): ByteArray? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val latch = CountDownLatch(1)
        val outRef = AtomicReference<ByteArray?>(null)
        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        try {
                            val hwBuffer = screenshot.hardwareBuffer
                            val colorSpace: ColorSpace = screenshot.colorSpace
                            val hwBitmap = Bitmap.wrapHardwareBuffer(hwBuffer, colorSpace)
                            hwBuffer.close()
                            if (hwBitmap != null) {
                                val softBitmap = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                hwBitmap.recycle()
                                if (softBitmap != null) {
                                    val longest = max(softBitmap.width, softBitmap.height).coerceAtLeast(1)
                                    val scaled = if (longest > maxDim) {
                                        val ratio = maxDim.toFloat() / longest.toFloat()
                                        Bitmap.createScaledBitmap(
                                            softBitmap,
                                            (softBitmap.width * ratio).toInt().coerceAtLeast(1),
                                            (softBitmap.height * ratio).toInt().coerceAtLeast(1),
                                            true
                                        )
                                    } else {
                                        softBitmap
                                    }
                                    val baos = ByteArrayOutputStream()
                                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                                    if (scaled !== softBitmap) scaled.recycle()
                                    softBitmap.recycle()
                                    outRef.set(baos.toByteArray())
                                }
                            }
                        } catch (_: Exception) {
                        } finally {
                            latch.countDown()
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        latch.countDown()
                    }
                }
            )
            latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            return null
        }
        return outRef.get()
    }

    private fun dispatchTapGesture(x: Float, y: Float, durationMs: Long = 70L): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    private fun findBestMatchingNode(root: AccessibilityNodeInfo, query: String): AccessibilityNodeInfo? {
        return findMatchingNodeRecursive(root, query, exactOnly = true)
            ?: findMatchingNodeRecursive(root, query, exactOnly = false)
    }

    private fun findMatchingNodeRecursive(
        node: AccessibilityNodeInfo?,
        query: String,
        exactOnly: Boolean
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        if (nodeMatchesQuery(node, query, exactOnly)) return node
        for (i in 0 until node.childCount) {
            val found = findMatchingNodeRecursive(node.getChild(i), query, exactOnly)
            if (found != null) return found
        }
        return null
    }

    private fun nodeMatchesQuery(node: AccessibilityNodeInfo, query: String, exactOnly: Boolean): Boolean {
        val q = query.trim()
        val candidates = buildList {
            node.text?.toString()?.trim()?.let { if (it.isNotEmpty()) add(it) }
            node.contentDescription?.toString()?.trim()?.let { if (it.isNotEmpty()) add(it) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                node.hintText?.toString()?.trim()?.let { if (it.isNotEmpty()) add(it) }
            }
        }
        return candidates.any { c ->
            if (exactOnly) c.equals(q, ignoreCase = true)
            else c.contains(q, ignoreCase = true)
        }
    }

    private fun collectEditableNodes(node: AccessibilityNodeInfo?, out: MutableList<AccessibilityNodeInfo>) {
        if (node == null) return
        if (node.isEditable && node.isEnabled) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            collectEditableNodes(node.getChild(i), out)
        }
    }

    private fun findScrollableAndPerform(node: AccessibilityNodeInfo?, action: Int): Boolean {
        if (node == null) return false
        if (node.isScrollable && node.performAction(action)) return true
        for (i in 0 until node.childCount) {
            if (findScrollableAndPerform(node.getChild(i), action)) return true
        }
        return false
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
