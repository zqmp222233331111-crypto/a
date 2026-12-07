package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max

class MayaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // On-demand queries inspect active windows cleanly when requested.
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instanceRef.get() === this) {
            instanceRef.clear()
        }
        super.onDestroy()
    }

    private fun activeRootNodes(): List<AccessibilityNodeInfo> {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        runCatching {
            windows?.forEach { win ->
                val type = win.type
                if (type == AccessibilityWindowInfo.TYPE_APPLICATION ||
                    type == AccessibilityWindowInfo.TYPE_SYSTEM
                ) {
                    win.root?.let { root ->
                        val pkg = root.packageName?.toString().orEmpty()
                        if (pkg != packageName) {
                            roots.add(root)
                        }
                    }
                }
            }
        }
        rootInActiveWindow?.let { activeRoot ->
            if (roots.none { it == activeRoot }) {
                roots.add(0, activeRoot)
            }
        }
        return roots
    }

    fun getActivePackageName(): String =
        rootInActiveWindow?.packageName?.toString().orEmpty()

    fun readVisibleText(maxChars: Int = 4200): String {
        val roots = activeRootNodes()
        if (roots.isEmpty()) return ""
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels.coerceAtLeast(1)
        val screenH = dm.heightPixels.coerceAtLeast(1)
        val builder = StringBuilder()
        val pkg = rootInActiveWindow?.packageName?.toString()
            ?: roots.firstOrNull()?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            builder.append("[APP: ").append(pkg).append(" | GRID: 0..1000x0..1000]")
        }
        val seenEntries = HashSet<String>()
        for (root in roots) {
            if (builder.length >= maxChars) break
            collectNodeText(root, builder, maxChars, screenW, screenH, seenEntries, depth = 0)
        }
        return builder.toString().trim()
    }

    private fun collectNodeText(
        node: AccessibilityNodeInfo?,
        out: StringBuilder,
        maxChars: Int,
        screenW: Int,
        screenH: Int,
        seen: HashSet<String>,
        depth: Int
    ) {
        if (node == null || out.length >= maxChars || depth > 28) return
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val inBounds = !rect.isEmpty &&
            rect.right > 0 && rect.bottom > 0 &&
            rect.left < screenW && rect.top < screenH

        val textLabel = node.text?.toString()?.trim().orEmpty()
        val descLabel = node.contentDescription?.toString()?.trim().orEmpty()
        val hintLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            node.hintText?.toString()?.trim().orEmpty()
        } else {
            ""
        }
        val mainLabel = textLabel.ifBlank { descLabel }.ifBlank { hintLabel }

        val normX = if (inBounds) ((rect.exactCenterX() / screenW) * 1000f).toInt().coerceIn(0, 1000) else -1
        val normY = if (inBounds) ((rect.exactCenterY() / screenH) * 1000f).toInt().coerceIn(0, 1000) else -1
        val coordTag = if (normX >= 0 && normY >= 0) "@$normX,$normY" else ""

        if (node.isVisibleToUser && inBounds) {
            val entry = when {
                node.isEditable -> {
                    val lbl = mainLabel.ifBlank { "text box" }
                    "[INPUT $coordTag: $lbl]"
                }
                node.isClickable && mainLabel.isNotBlank() -> "[BTN $coordTag: $mainLabel]"
                node.isClickable && rect.width() >= 24 && rect.height() >= 24 -> "[TAP_AREA $coordTag]"
                mainLabel.isNotBlank() -> {
                    if (coordTag.isNotBlank()) "$mainLabel ($coordTag)" else mainLabel
                }
                else -> ""
            }
            if (entry.isNotBlank() && seen.add(entry)) {
                if (out.isNotEmpty()) out.append(" | ")
                out.append(entry)
            }
        }

        for (i in 0 until node.childCount) {
            if (out.length >= maxChars) break
            collectNodeText(node.getChild(i), out, maxChars, screenW, screenH, seen, depth + 1)
        }
    }

    fun tapAtNormalized(normX: Int, normY: Int): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat().coerceAtLeast(100f)
        val h = dm.heightPixels.toFloat().coerceAtLeast(100f)
        val px = (normX.coerceIn(0, 1000) / 1000f) * w
        val py = (normY.coerceIn(0, 1000) / 1000f) * h
        return dispatchTapGesture(px, py, durationMs = 75L)
    }

    fun longPressAtNormalized(normX: Int, normY: Int): Boolean {
        val dm = resources.displayMetrics
        val w = dm.widthPixels.toFloat().coerceAtLeast(100f)
        val h = dm.heightPixels.toFloat().coerceAtLeast(100f)
        val px = (normX.coerceIn(0, 1000) / 1000f) * w
        val py = (normY.coerceIn(0, 1000) / 1000f) * h
        return dispatchTapGesture(px, py, durationMs = 700L)
    }

    fun tapByText(query: String): Boolean {
        val clean = query.trim()
        if (clean.isBlank()) return false
        val roots = activeRootNodes()
        if (roots.isEmpty()) return false

        val node = findBestMatchingNode(roots, clean) ?: return false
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
        val roots = activeRootNodes()
        if (roots.isEmpty()) return false

        val node = findBestMatchingNode(roots, clean) ?: return false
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
        val cleanHint = targetFieldHint.trim()
        var roots = activeRootNodes()
        if (roots.isEmpty()) return false

        var editableNodes = collectAllEditableNodes(roots)

        // If no editable field is open yet (e.g., collapsed Search button), tap hint button first
        if (editableNodes.isEmpty() && cleanHint.isNotBlank()) {
            if (tapByText(cleanHint)) {
                sleepIfNotMain(340L)
                roots = activeRootNodes()
                editableNodes = collectAllEditableNodes(roots)
            }
        }

        val chosenNode = when {
            cleanHint.isNotBlank() -> {
                editableNodes.firstOrNull { nodeMatchesQuery(it, cleanHint, exactOnly = true) }
                    ?: editableNodes.firstOrNull { nodeMatchesQuery(it, cleanHint, exactOnly = false) }
                    ?: run {
                        if (tapByText(cleanHint)) {
                            sleepIfNotMain(280L)
                            val updated = collectAllEditableNodes(activeRootNodes())
                            updated.firstOrNull { it.isFocused } ?: updated.firstOrNull()
                        } else {
                            editableNodes.firstOrNull { it.isFocused } ?: editableNodes.firstOrNull()
                        }
                    }
            }
            else -> {
                roots.firstNotNullOfOrNull { r ->
                    r.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }
                } ?: editableNodes.firstOrNull { it.isFocused }
                    ?: editableNodes.firstOrNull()
            }
        } ?: return false

        chosenNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        chosenNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        sleepIfNotMain(160L)

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        var setOk = chosenNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

        // Verify or fallback to Clipboard + ACTION_PASTE for stubborn WebViews/Compose/chat inputs
        if (!setOk) {
            setOk = pasteViaClipboard(chosenNode, text)
        } else if (text.isNotBlank()) {
            chosenNode.refresh()
            val currentText = chosenNode.text?.toString().orEmpty()
            if (currentText.isBlank()) {
                val pasted = pasteViaClipboard(chosenNode, text)
                if (pasted) setOk = true
            }
        }

        if (setOk && submit) {
            sleepIfNotMain(140L)
            val imeDone = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                chosenNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
            } else {
                false
            }
            if (!imeDone) {
                val submitLabels = listOf(
                    "Search", "Send", "Go", "Done", "Submit", "Next",
                    "খুঁজুন", "পাঠান", "खोजें", "भेजें"
                )
                for (lbl in submitLabels) {
                    if (tapByText(lbl)) break
                }
            }
        }
        return setOk
    }

    private fun pasteViaClipboard(node: AccessibilityNodeInfo, text: String): Boolean {
        return runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("MayaInput", text))
            node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }.getOrDefault(false)
    }

    private fun sleepIfNotMain(ms: Long) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            runCatching { Thread.sleep(ms) }
        }
    }

    private fun collectAllEditableNodes(roots: List<AccessibilityNodeInfo>): List<AccessibilityNodeInfo> {
        val editable = mutableListOf<AccessibilityNodeInfo>()
        for (root in roots) {
            collectEditableNodes(root, editable, depth = 0)
        }
        return editable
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
        return dispatchAndAwaitGesture(gesture, timeoutMs = 900L)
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
        maxDim: Int = 1080,
        quality: Int = 75,
        timeoutMs: Long = 2400L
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

    private fun dispatchTapGesture(x: Float, y: Float, durationMs: Long = 75L): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchAndAwaitGesture(gesture, timeoutMs = durationMs + 700L)
    }

    private fun dispatchAndAwaitGesture(gesture: GestureDescription, timeoutMs: Long): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return dispatchGesture(gesture, null, null)
        }
        val latch = CountDownLatch(1)
        val completed = AtomicBoolean(false)
        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    completed.set(true)
                    latch.countDown()
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    completed.set(false)
                    latch.countDown()
                }
            },
            null
        )
        if (!dispatched) return false
        runCatching { latch.await(timeoutMs, TimeUnit.MILLISECONDS) }
        return completed.get()
    }

    private fun findBestMatchingNode(roots: List<AccessibilityNodeInfo>, query: String): AccessibilityNodeInfo? {
        val candidates = mutableListOf<Pair<Int, AccessibilityNodeInfo>>()
        for (root in roots) {
            collectMatchingNodes(root, query, candidates, depth = 0)
        }
        return candidates.maxByOrNull { it.first }?.second
    }

    private fun collectMatchingNodes(
        node: AccessibilityNodeInfo?,
        query: String,
        out: MutableList<Pair<Int, AccessibilityNodeInfo>>,
        depth: Int
    ) {
        if (node == null || depth > 28) return
        val q = query.trim()
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (node.isVisibleToUser && !rect.isEmpty) {
            val labels = buildList {
                node.text?.toString()?.trim()?.let { if (it.isNotEmpty()) add(it) }
                node.contentDescription?.toString()?.trim()?.let { if (it.isNotEmpty()) add(it) }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    node.hintText?.toString()?.trim()?.let { if (it.isNotEmpty()) add(it) }
                }
            }
            var bestScore = 0
            for (lbl in labels) {
                val base = when {
                    lbl.equals(q, ignoreCase = true) -> 100
                    lbl.startsWith(q, ignoreCase = true) -> 70
                    lbl.contains(q, ignoreCase = true) -> 45
                    else -> 0
                }
                if (base > bestScore) bestScore = base
            }
            if (bestScore > 0) {
                val clickableBonus = if (node.isClickable) 25 else 0
                val enabledBonus = if (node.isEnabled) 10 else -50
                out.add((bestScore + clickableBonus + enabledBonus) to node)
            }
        }
        for (i in 0 until node.childCount) {
            collectMatchingNodes(node.getChild(i), query, out, depth + 1)
        }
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

    private fun collectEditableNodes(
        node: AccessibilityNodeInfo?,
        out: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (node == null || depth > 28) return
        if (node.isEditable && node.isEnabled && node.isVisibleToUser) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            collectEditableNodes(node.getChild(i), out, depth + 1)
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
