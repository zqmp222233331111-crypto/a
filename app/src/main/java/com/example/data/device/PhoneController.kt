package com.example.data.device

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import com.example.model.MusicAppChoice
import com.example.service.MayaAccessibilityService
import com.example.service.MayaNotificationListenerService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DeviceActionResult(
    val success: Boolean,
    val message: String
)

data class CacheCleanerProgress(
    val isRunning: Boolean = false,
    val cleanedCount: Int = 0,
    val totalCount: Int = 0,
    val currentAppName: String = "",
    val lastSummary: String = "",
    val ownCacheClearedKb: Long = 0L
)

class PhoneController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var cacheCleanerJob: Job? = null
    private var torchEnabled = false

    private val _cacheProgress = MutableStateFlow(CacheCleanerProgress())
    val cacheProgress: StateFlow<CacheCleanerProgress> = _cacheProgress.asStateFlow()

    fun isAccessibilityReady(): Boolean = MayaAccessibilityService.isEnabled()

    fun toggleFlashlight(turnOn: Boolean? = null): DeviceActionResult {
        return runCatching {
            val camMgr = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = camMgr.cameraIdList.firstOrNull { id ->
                camMgr.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return DeviceActionResult(false, "No flashlight available on this device.")
            val next = turnOn ?: !torchEnabled
            camMgr.setTorchMode(cameraId, next)
            torchEnabled = next
            DeviceActionResult(true, if (next) "Flashlight turned ON." else "Flashlight turned OFF.")
        }.getOrElse {
            DeviceActionResult(false, "Could not control flashlight: ${it.localizedMessage}")
        }
    }

    fun openApp(appQuery: String): DeviceActionResult {
        val pm = context.packageManager
        val q = appQuery.trim().lowercase()
        val aliases = mapOf(
            "whatsapp" to "com.whatsapp",
            "youtube studio" to "com.google.android.apps.youtube.creator",
            "yt studio" to "com.google.android.apps.youtube.creator",
            "youtube" to "com.google.android.youtube",
            "youtube music" to "com.google.android.apps.youtube.music",
            "spotify" to "com.spotify.music",
            "chrome" to "com.android.chrome",
            "maps" to "com.google.android.apps.maps",
            "gmail" to "com.google.android.gm"
        )
        val exactPkg = aliases.entries.firstOrNull { q.contains(it.key) }?.value
        val intent = if (exactPkg != null) {
            pm.getLaunchIntentForPackage(exactPkg)
        } else {
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = pm.queryIntentActivities(launcherIntent, 0)
                .firstOrNull { ri ->
                    val label = ri.loadLabel(pm).toString().lowercase()
                    label.contains(q) || ri.activityInfo.packageName.lowercase().contains(q)
                }
            resolved?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
        }

        if (intent == null) {
            return DeviceActionResult(false, "Could not find installed app matching '$appQuery'.")
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return DeviceActionResult(true, "Opened $appQuery.")
    }

    fun openYouTubeStudio(videoIdOrEmpty: String = ""): DeviceActionResult {
        val cleanId = videoIdOrEmpty.trim()
        val pm = context.packageManager
        val studioIntent = pm.getLaunchIntentForPackage("com.google.android.apps.youtube.creator")
        if (cleanId.isNotBlank()) {
            val deepUri = Uri.parse("https://studio.youtube.com/video/$cleanId/edit")
            val deepIntent = Intent(Intent.ACTION_VIEW, deepUri).apply {
                if (studioIntent != null) setPackage("com.google.android.apps.youtube.creator")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return runCatching {
                context.startActivity(deepIntent)
                DeviceActionResult(true, "Opened YouTube Studio for video $cleanId.")
            }.getOrElse {
                context.startActivity(Intent(Intent.ACTION_VIEW, deepUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                DeviceActionResult(true, "Opened YouTube Studio web link for $cleanId.")
            }
        }
        return if (studioIntent != null) {
            studioIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(studioIntent)
            DeviceActionResult(true, "Opened YouTube Studio app.")
        } else {
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://studio.youtube.com"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(web)
            DeviceActionResult(true, "Opened YouTube Studio in browser.")
        }
    }

    fun openSystemSettings(section: String): DeviceActionResult {
        val action = when (section.lowercase()) {
            "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "notifications", "notification" -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            "storage" -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return DeviceActionResult(true, "Opened $section settings.")
    }

    fun setAlarm(hour: Int, minute: Int, label: String = "Maya Alarm"): DeviceActionResult {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceActionResult(true, "Opened alarm setup for %02d:%02d.".format(hour, minute))
        }.getOrElse {
            DeviceActionResult(false, "Failed to open alarm setup: ${it.localizedMessage}")
        }
    }

    fun startTimer(seconds: Int, label: String = "Maya Timer"): DeviceActionResult {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            DeviceActionResult(true, "Started ${seconds}s timer.")
        }.getOrElse {
            DeviceActionResult(false, "Timer setup error: ${it.localizedMessage}")
        }
    }

    fun dialPhone(phoneNumber: String): DeviceActionResult {
        val clean = phoneNumber.trim()
        if (clean.isBlank()) return DeviceActionResult(false, "Phone number is blank.")
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return DeviceActionResult(true, "Opened dialer for $clean.")
    }

    fun openWhatsAppMessage(phoneOrEmpty: String, message: String): DeviceActionResult {
        val encoded = Uri.encode(message)
        val uri = if (phoneOrEmpty.isNotBlank()) {
            val digits = phoneOrEmpty.filter { it.isDigit() }
            Uri.parse("https://wa.me/$digits?text=$encoded")
        } else {
            Uri.parse("https://wa.me/?text=$encoded")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            DeviceActionResult(true, "Opened WhatsApp compose screen.")
        }.getOrElse {
            // Fallback without package lock
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            DeviceActionResult(true, "Opened WhatsApp link.")
        }
    }

    fun playMusicQuery(query: String, choice: MusicAppChoice): DeviceActionResult {
        val encoded = Uri.encode(query)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=$encoded")).apply {
            if (choice == MusicAppChoice.SPOTIFY) {
                data = Uri.parse("spotify:search:$encoded")
            }
            setPackage(choice.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            DeviceActionResult(true, "Searching '$query' in ${choice.label}.")
        }.getOrElse {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            DeviceActionResult(true, "Opened YouTube search for '$query'.")
        }
    }

    fun readRecentNotifications(limit: Int = 5): DeviceActionResult {
        val list = MayaNotificationListenerService.notifications.value.take(limit)
        if (list.isEmpty()) {
            val connected = MayaNotificationListenerService.isConnected.value
            return DeviceActionResult(
                connected,
                if (connected) "No unread notifications right now."
                else "Notification Reader permission is not enabled yet."
            )
        }
        val text = list.joinToString("\n") { "${it.appName}: ${it.title} — ${it.text}" }
        return DeviceActionResult(true, text)
    }

    // ---- Multi-Step Autonomous Accessibility Actions ----

    suspend fun waitAndInspectScreen(delayMs: Long = 900L): DeviceActionResult = withContext(Dispatchers.Main) {
        delay(delayMs.coerceIn(250L, 4000L))
        val svc = MayaAccessibilityService.getInstance()
            ?: return@withContext DeviceActionResult(false, "Accessibility service is not enabled.")
        DeviceActionResult(true, svc.dumpScreenSnapshot())
    }

    fun inspectScreenNow(): DeviceActionResult {
        val svc = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service is not enabled.")
        return DeviceActionResult(true, svc.dumpScreenSnapshot())
    }

    fun tapScreenTarget(label: String): DeviceActionResult {
        val svc = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service is not enabled.")
        val ok = svc.tapNodeByText(label)
        return DeviceActionResult(ok, if (ok) "Tapped '$label'." else "Could not find clickable node '$label'.")
    }

    fun tapAt(x: Float, y: Float): DeviceActionResult {
        val svc = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service is not enabled.")
        val ok = svc.tapAt(x, y)
        return DeviceActionResult(ok, if (ok) "Tapped at ($x, $y)." else "Gesture tap failed.")
    }

    fun typeIntoFocusedField(text: String): DeviceActionResult {
        val svc = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service is not enabled.")
        val ok = svc.typeText(text)
        return DeviceActionResult(ok, if (ok) "Typed text." else "No editable field found on screen.")
    }

    fun scrollScreen(direction: String): DeviceActionResult {
        val svc = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service is not enabled.")
        val ok = svc.scroll(direction)
        return DeviceActionResult(ok, if (ok) "Scrolled $direction." else "Scroll gesture failed.")
    }

    fun navigateBack(): DeviceActionResult {
        val svc = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service is not enabled.")
        return DeviceActionResult(svc.pressBack(), "Pressed Back.")
    }

    fun navigateHome(): DeviceActionResult {
        val svc = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service is not enabled.")
        return DeviceActionResult(svc.pressHome(), "Pressed Home.")
    }

    // ---- One-Command Cache Cleaner ----

    fun clearOwnCacheKb(): Long {
        fun dirSizeKb(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            return dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() } / 1024L
        }
        val freed = dirSizeKb(context.cacheDir) + dirSizeKb(context.codeCacheDir)
        runCatching { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() } }
        runCatching { context.codeCacheDir.listFiles()?.forEach { it.deleteRecursively() } }
        return freed
    }

    /**
     * Clears Maya's own cache immediately, then iterates installed non-system apps
     * via MayaAccessibilityService (App Info -> Storage -> Clear cache ONLY; never Clear Data).
     * Launches asynchronously so Live Calls never block or drop ping/pong.
     */
    fun startClearAllAppCaches(maxApps: Int = 25): DeviceActionResult {
        if (_cacheProgress.value.isRunning) {
            return DeviceActionResult(true, "Cache cleaner is already running (${_cacheProgress.value.cleanedCount}/${_cacheProgress.value.totalCount}).")
        }

        val ownKb = clearOwnCacheKb()
        val svc = MayaAccessibilityService.getInstance()
        if (svc == null) {
            _cacheProgress.value = CacheCleanerProgress(
                isRunning = false,
                cleanedCount = 1,
                totalCount = 1,
                ownCacheClearedKb = ownKb,
                lastSummary = "Cleared Maya cache (${ownKb} KB). Enable Accessibility Service to sweep all other apps automatically."
            )
            return DeviceActionResult(
                false,
                "Cleared Maya's own cache (${ownKb} KB). Please enable Maya Accessibility Service in Settings so I can clear all other apps automatically."
            )
        }

        val pm = context.packageManager
        val userApps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { ai ->
                ai.packageName != context.packageName &&
                    (ai.flags and ApplicationInfo.FLAG_SYSTEM) == 0 &&
                    pm.getLaunchIntentForPackage(ai.packageName) != null
            }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }
            .take(maxApps.coerceIn(1, 60))

        if (userApps.isEmpty()) {
            _cacheProgress.value = CacheCleanerProgress(
                isRunning = false,
                cleanedCount = 1,
                totalCount = 1,
                ownCacheClearedKb = ownKb,
                lastSummary = "Cleared Maya cache (${ownKb} KB). No additional user apps queued."
            )
            return DeviceActionResult(true, "Cleared Maya cache (${ownKb} KB).")
        }

        cacheCleanerJob = scope.launch {
            var processed = 0
            var cacheTapped = 0
            _cacheProgress.value = CacheCleanerProgress(
                isRunning = true,
                cleanedCount = 0,
                totalCount = userApps.size,
                ownCacheClearedKb = ownKb,
                currentAppName = ""
            )

            try {
                for (appInfo in userApps) {
                    val label = pm.getApplicationLabel(appInfo).toString()
                    _cacheProgress.value = _cacheProgress.value.copy(
                        cleanedCount = processed,
                        currentAppName = label
                    )

                    val settingsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", appInfo.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    withContext(Dispatchers.Main) {
                        context.startActivity(settingsIntent)
                    }
                    delay(1000L)

                    val activeSvc = MayaAccessibilityService.getInstance() ?: break
                    val clickedStorage = withContext(Dispatchers.Main) {
                        activeSvc.clickStorageRow()
                    }
                    if (!clickedStorage) {
                        // Retry once after slight scroll
                        withContext(Dispatchers.Main) { activeSvc.scroll("down") }
                        delay(450L)
                        withContext(Dispatchers.Main) { activeSvc.clickStorageRow() }
                    }
                    delay(850L)

                    val outcome = withContext(Dispatchers.Main) {
                        activeSvc.clickClearCacheSafe()
                    }
                    if (outcome == MayaAccessibilityService.ClearCacheTapOutcome.CLICKED) {
                        cacheTapped++
                    }
                    processed++
                    delay(350L)
                }

                // Return user cleanly back home or to Maya
                val summary = "Processed $processed apps ($cacheTapped caches cleared, +${ownKb} KB Maya cache)."
                _cacheProgress.value = CacheCleanerProgress(
                    isRunning = false,
                    cleanedCount = processed,
                    totalCount = userApps.size,
                    ownCacheClearedKb = ownKb,
                    lastSummary = summary
                )
            } catch (e: CancellationException) {
                val summary = "Stopped after $processed/${userApps.size} apps ($cacheTapped cleared)."
                _cacheProgress.value = _cacheProgress.value.copy(
                    isRunning = false,
                    lastSummary = summary
                )
                throw e
            }
        }

        return DeviceActionResult(
            true,
            "Cleared Maya cache (${ownKb} KB) and started clearing cache across ${userApps.size} installed apps in the background. Say stop cache cleaner anytime to pause."
        )
    }

    fun stopCacheCleaner(): DeviceActionResult {
        val wasRunning = _cacheProgress.value.isRunning
        cacheCleanerJob?.cancel()
        cacheCleanerJob = null
        _cacheProgress.value = _cacheProgress.value.copy(isRunning = false)
        return DeviceActionResult(
            true,
            if (wasRunning) "Cache cleaner stopped." else "Cache cleaner was not running."
        )
    }
}
