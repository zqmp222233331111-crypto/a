package com.example.data.device

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.example.model.MusicAppChoice
import com.example.service.MayaAccessibilityService
import com.example.service.MayaNotificationListenerService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DeviceActionResult(
    val success: Boolean,
    val message: String
)

class PhoneController(context: Context) {
    private val appContext = context.applicationContext

    fun toggleFlashlight(turnOn: Boolean): DeviceActionResult {
        return try {
            val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return DeviceActionResult(false, "Is device me flashlight available nahi hai.")
            cameraManager.setTorchMode(cameraId, turnOn)
            DeviceActionResult(true, if (turnOn) "Flashlight ON kar diya." else "Flashlight OFF kar diya.")
        } catch (e: Exception) {
            DeviceActionResult(false, e.localizedMessage ?: "Flashlight toggle nahi ho paaya.")
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String): DeviceActionResult {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Maya Alarm" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            DeviceActionResult(true, "Alarm set prompt khol diya: %02d:%02d".format(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        } catch (e: Exception) {
            DeviceActionResult(false, e.localizedMessage ?: "Alarm app nahi khul paaya.")
        }
    }

    fun setTimer(seconds: Int, label: String): DeviceActionResult {
        return try {
            val safeSeconds = seconds.coerceIn(5, 86_400)
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Maya Timer" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            DeviceActionResult(true, "Timer start prompt khol diya: ${safeSeconds}s")
        } catch (e: Exception) {
            DeviceActionResult(false, e.localizedMessage ?: "Timer app nahi khul paaya.")
        }
    }

    fun resolveContactNumber(nameOrNumber: String): Pair<String, String?> {
        val raw = nameOrNumber.trim()
        val hasDigits = raw.any { it.isDigit() } && raw.count { it.isDigit() } >= 4
        if (hasDigits) return raw to null

        val hasContactsPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasContactsPerm || raw.isBlank()) return raw to null

        return runCatching {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
            val selectionArgs = arrayOf("%$raw%")
            appContext.contentResolver.query(uri, projection, selection, selectionArgs, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val foundName = cursor.getString(0)
                    val foundNum = cursor.getString(1)?.replace(Regex("[\\s-]+"), "").orEmpty()
                    if (foundNum.isNotBlank()) return@runCatching foundNum to foundName
                }
            }
            raw to null
        }.getOrDefault(raw to null)
    }

    fun makePhoneCall(target: String): DeviceActionResult {
        val (resolvedNumber, contactName) = resolveContactNumber(target)
        if (resolvedNumber.isBlank() || resolvedNumber.none { it.isDigit() }) {
            return DeviceActionResult(false, "Contact ya phone number nahi mila: $target")
        }
        val hasCallPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        return try {
            val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
            val intent = Intent(action, Uri.parse("tel:${Uri.encode(resolvedNumber)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            val who = contactName?.let { "$it ($resolvedNumber)" } ?: resolvedNumber
            DeviceActionResult(
                true,
                if (hasCallPerm) "Call laga rahi hoon: $who" else "Dialer khol diya: $who"
            )
        } catch (e: Exception) {
            DeviceActionResult(false, e.localizedMessage ?: "Call nahi lag paayi.")
        }
    }

    fun sendSms(target: String, message: String): DeviceActionResult {
        val (resolvedNumber, contactName) = resolveContactNumber(target)
        val cleanMsg = message.trim()
        if (resolvedNumber.isBlank() || resolvedNumber.none { it.isDigit() }) {
            return DeviceActionResult(false, "SMS bhejne ke liye valid number ya contact nahi mila: $target")
        }
        val who = contactName?.let { "$it ($resolvedNumber)" } ?: resolvedNumber
        val hasSmsPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasSmsPerm && cleanMsg.isNotBlank()) {
            val sent = runCatching {
                @Suppress("DEPRECATION")
                val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    appContext.getSystemService(SmsManager::class.java)
                } else {
                    SmsManager.getDefault()
                }
                val parts = smsManager.divideMessage(cleanMsg)
                if (parts.size > 1) {
                    smsManager.sendMultipartTextMessage(resolvedNumber, null, parts, null, null)
                } else {
                    smsManager.sendTextMessage(resolvedNumber, null, cleanMsg, null, null)
                }
            }.isSuccess
            if (sent) {
                return DeviceActionResult(true, "$who ko SMS bhej diya.")
            }
        }
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(resolvedNumber)}")).apply {
                putExtra("sms_body", cleanMsg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            DeviceActionResult(true, "Messages app me $who ke liye SMS ready kar diya.")
        } catch (e: Exception) {
            DeviceActionResult(false, e.localizedMessage ?: "SMS app nahi khul paaya.")
        }
    }

    fun draftEmail(toEmail: String, subject: String, body: String): DeviceActionResult {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(toEmail.trim())}")).apply {
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            DeviceActionResult(true, "Email app me draft khol diya.")
        } catch (e: Exception) {
            DeviceActionResult(false, e.localizedMessage ?: "Email app nahi khul paaya.")
        }
    }

    fun playMusic(query: String, choice: MusicAppChoice): DeviceActionResult {
        return try {
            val encoded = Uri.encode(query.ifBlank { "Kesariya" })
            val url = when (choice) {
                MusicAppChoice.YT_MUSIC -> "https://music.youtube.com/search?q=$encoded"
                MusicAppChoice.SPOTIFY -> "https://open.spotify.com/search/$encoded"
                MusicAppChoice.YOUTUBE -> "https://www.youtube.com/results?search_query=$encoded"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            DeviceActionResult(true, "${choice.label} me \"$query\" khol diya.")
        } catch (e: Exception) {
            DeviceActionResult(false, e.localizedMessage ?: "Music player nahi khul paaya.")
        }
    }

    fun listInstalledApps(query: String = ""): DeviceActionResult {
        val apps = queryLauncherApps()
        if (apps.isEmpty()) {
            return DeviceActionResult(false, "Installed apps list nahi mil paayi.")
        }
        val clean = query.trim().lowercase()
        val filtered = if (clean.isBlank()) apps else apps.filter { (label, pkg) ->
            label.lowercase().contains(clean) || pkg.lowercase().contains(clean)
        }
        val shown = filtered.take(35).joinToString(", ") { it.first }
        return if (shown.isBlank()) {
            DeviceActionResult(false, "\"$query\" naam ka koi app phone me nahi mila.")
        } else {
            DeviceActionResult(true, "Installed apps (${filtered.size}): $shown")
        }
    }

    private fun queryLauncherApps(): List<Pair<String, String>> {
        val pm = appContext.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }
        return resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                label to pkg
            }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
    }

    private fun findAndLaunchInstalledApp(rawQuery: String): DeviceActionResult? {
        val key = rawQuery.trim().lowercase()
        if (key.isBlank()) return null

        val normalizedKey = key
            .replace("app", "")
            .replace("open", "")
            .replace("kholo", "")
            .replace("chalu karo", "")
            .trim()
            .ifBlank { key }

        val aliasPackage = when {
            "play store" in normalizedKey || "google play" in normalizedKey || normalizedKey == "playstore" -> "com.android.vending"
            normalizedKey == "fb" || "facebook" in normalizedKey -> "com.facebook.katana"
            "whatsapp" in normalizedKey -> "com.whatsapp"
            "yt music" in normalizedKey || "youtube music" in normalizedKey -> "com.google.android.apps.youtube.music"
            "youtube" in normalizedKey -> "com.google.android.youtube"
            "spotify" in normalizedKey -> "com.spotify.music"
            "chrome" in normalizedKey || "browser" in normalizedKey -> "com.android.chrome"
            "gmail" in normalizedKey || normalizedKey == "mail" -> "com.google.android.gm"
            "instagram" in normalizedKey || normalizedKey == "insta" -> "com.instagram.android"
            "telegram" in normalizedKey -> "org.telegram.messenger"
            "messenger" in normalizedKey -> "com.facebook.orca"
            else -> null
        }

        val pm = appContext.packageManager
        if (aliasPackage != null) {
            val direct = pm.getLaunchIntentForPackage(aliasPackage)
            if (direct != null) {
                direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(direct)
                return DeviceActionResult(true, "$rawQuery khol diya.")
            }
        }

        val installed = queryLauncherApps()
        val compactKey = normalizedKey.replace(" ", "")
        val match = installed.firstOrNull { (label, _) -> label.equals(normalizedKey, ignoreCase = true) }
            ?: installed.firstOrNull { (label, _) -> label.replace(" ", "").equals(compactKey, ignoreCase = true) }
            ?: installed.firstOrNull { (label, _) -> label.lowercase().startsWith(normalizedKey) }
            ?: installed.firstOrNull { (label, pkg) ->
                label.lowercase().contains(normalizedKey) ||
                    pkg.lowercase().contains(compactKey)
            }
            ?: run {
                val tokens = normalizedKey.split(Regex("\\s+")).filter { it.length >= 2 }
                if (tokens.isEmpty()) null
                else installed.firstOrNull { (label, _) ->
                    val low = label.lowercase()
                    tokens.all { it in low }
                }
            }

        if (match != null) {
            val (label, pkg) = match
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(launchIntent)
                return DeviceActionResult(true, "$label khol diya.")
            }
        }
        return null
    }

    fun openAppOrTarget(target: String): DeviceActionResult {
        val raw = target.trim()
        val key = raw.lowercase()
        return try {
            // 1. Try launching any installed app on phone first (Play Store, Facebook, Games, etc.)
            findAndLaunchInstalledApp(raw)?.let { return it }

            when {
                "play store" in key || "google play" in key -> launchPackageOrUrl("com.android.vending", "https://play.google.com/store", "Google Play Store")
                "whatsapp" in key -> launchPackageOrUrl("com.whatsapp", "https://wa.me/", "WhatsApp")
                "yt music" in key || "youtube music" in key -> launchPackageOrUrl("com.google.android.apps.youtube.music", "https://music.youtube.com", "YT Music")
                "youtube" in key -> launchPackageOrUrl("com.google.android.youtube", "https://www.youtube.com", "YouTube")
                "spotify" in key -> launchPackageOrUrl("com.spotify.music", "https://open.spotify.com", "Spotify")
                "chrome" in key || "browser" in key -> launchPackageOrUrl("com.android.chrome", "https://www.google.com", "Chrome")
                "gmail" in key || "mail" in key -> launchPackageOrUrl("com.google.android.gm", "mailto:", "Gmail")
                "map" in key || "navigation" in key -> {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    DeviceActionResult(true, "Maps khol diya.")
                }
                "camera" in key -> {
                    val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    DeviceActionResult(true, "Camera khol diya.")
                }
                "clock" in key || "alarm" in key -> {
                    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    DeviceActionResult(true, "Clock & Alarms khol diya.")
                }
                "setting" in key -> openSystemPanel("settings")
                key.startsWith("http://") || key.startsWith("https://") -> {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(raw)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    DeviceActionResult(true, "Link khol diya.")
                }
                else -> {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(raw)}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    DeviceActionResult(true, "Search khol diya: $raw")
                }
            }
        } catch (e: Exception) {
            DeviceActionResult(false, e.localizedMessage ?: "$target open nahi ho paaya.")
        }
    }

    private fun launchPackageOrUrl(packageName: String, fallbackUrl: String, label: String): DeviceActionResult {
        val pm = appContext.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName)
        return if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launchIntent)
            DeviceActionResult(true, "$label khol diya.")
        } else {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(webIntent)
            DeviceActionResult(true, "$label web pe khol diya.")
        }
    }

    fun openSystemPanel(panel: String): DeviceActionResult {
        val key = panel.trim().lowercase()
        return try {
            val action = when {
                "wifi" in key -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_WIFI else Settings.ACTION_WIFI_SETTINGS
                "internet" in key || "data" in key -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIRELESS_SETTINGS
                "volume" in key || "sound" in key -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS
                "bluetooth" in key -> Settings.ACTION_BLUETOOTH_SETTINGS
                "display" in key || "brightness" in key -> Settings.ACTION_DISPLAY_SETTINGS
                else -> Settings.ACTION_SETTINGS
            }
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            appContext.startActivity(intent)
            DeviceActionResult(true, "$panel settings panel khol diya.")
        } catch (e: Exception) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { appContext.startActivity(fallback) }
            DeviceActionResult(true, "Device Settings khol diya.")
        }
    }

    fun readRecentNotifications(filterApp: String = ""): DeviceActionResult {
        if (!MayaNotificationListenerService.isEnabled(appContext)) {
            return DeviceActionResult(false, "Notification access abhi on nahi hai. Settings -> Permissions me 'Notification access' on karein.")
        }
        val items = MayaNotificationListenerService.getRecent(filterApp, limit = 6)
        if (items.isEmpty()) {
            return DeviceActionResult(true, "Abhi koi naya notification nahi mila.")
        }
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val summary = items.joinToString("; ") { item ->
            val time = fmt.format(Date(item.timestampMs))
            "${item.appLabel} ($time) - ${item.title}: ${item.text.take(80)}"
        }
        return DeviceActionResult(true, summary)
    }

    fun readActiveScreen(): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service on nahi hai. Settings -> Permissions me 'Accessibility service' on karein.")
        val text = service.readVisibleText()
        return if (text.isBlank()) {
            DeviceActionResult(false, "Current screen par koi readable text nahi mila.")
        } else {
            DeviceActionResult(true, text)
        }
    }

    fun captureScreenForVision(): Pair<DeviceActionResult, ByteArray?> {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service on nahi hai. Settings -> Permissions me 'Accessibility service' on karein.") to null
        val jpeg = service.captureScreenJpegBlocking()
        val text = service.readVisibleText()
        val msg = buildString {
            if (jpeg != null) append("Screen screenshot captured (${jpeg.size / 1024} KB). ")
            if (text.isNotBlank()) append("Screen elements: $text")
            if (jpeg == null && text.isBlank()) append("Screen capture unavailable.")
        }.trim()
        return DeviceActionResult(jpeg != null || text.isNotBlank(), msg) to jpeg
    }

    fun tapOnScreen(label: String): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service on nahi hai. Settings -> Permissions me 'Accessibility service' on karein.")
        val ok = service.tapByText(label)
        return if (ok) {
            DeviceActionResult(true, "\"$label\" par tap kar diya.")
        } else {
            DeviceActionResult(false, "Screen par \"$label\" button nahi mila.")
        }
    }

    fun longPressOnScreen(label: String): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service on nahi hai. Settings -> Permissions me 'Accessibility service' on karein.")
        val ok = service.longPressByText(label)
        return if (ok) {
            DeviceActionResult(true, "\"$label\" par long press kar diya.")
        } else {
            DeviceActionResult(false, "Screen par \"$label\" element nahi mila.")
        }
    }

    fun typeOnScreen(text: String, targetFieldHint: String = "", submit: Boolean = false): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service on nahi hai. Settings -> Permissions me 'Accessibility service' on karein.")
        val ok = service.typeText(text, targetFieldHint, submit)
        return if (ok) {
            DeviceActionResult(true, "Screen par type kar diya: ${text.take(40)}")
        } else {
            DeviceActionResult(false, "Screen par koi editable input box nahi mila.")
        }
    }

    fun performSystemNavigation(action: String): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, "Accessibility service on nahi hai. Settings -> Permissions me 'Accessibility service' on karein.")
        val clean = action.trim().lowercase()
        val ok = when {
            "scroll down" in clean || "scroll forward" in clean || "swipe down" in clean -> service.swipeDirection("down") || service.scrollScreen(forward = true)
            "scroll up" in clean || "scroll back" in clean || "swipe up" in clean -> service.swipeDirection("up") || service.scrollScreen(forward = false)
            "swipe left" in clean || "scroll left" in clean -> service.swipeDirection("left")
            "swipe right" in clean || "scroll right" in clean -> service.swipeDirection("right")
            else -> service.performGlobalNavigation(clean)
        }
        return if (ok) {
            DeviceActionResult(true, "System action \"$action\" execute ho gaya.")
        } else {
            DeviceActionResult(false, "System action \"$action\" nahi ho paaya.")
        }
    }

    @SuppressLint("MissingPermission")
    fun getCurrentLocationSummary(): DeviceActionResult {
        val hasFine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            return DeviceActionResult(false, "Location permission allow nahi hai.")
        }
        return runCatching {
            val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            val loc = providers.firstNotNullOfOrNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            if (loc != null) {
                DeviceActionResult(true, "Coordinates: %.4f, %.4f".format(loc.latitude, loc.longitude))
            } else {
                DeviceActionResult(false, "Location fix abhi available nahi hai.")
            }
        }.getOrElse {
            DeviceActionResult(false, it.localizedMessage ?: "Location read nahi ho paayi.")
        }
    }
}
