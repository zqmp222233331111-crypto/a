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
import com.example.model.AppLanguage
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

    @Volatile
    var language: AppLanguage = AppLanguage.BANGLA

    private fun msg(bn: String, hi: String, en: String): String = when (language) {
        AppLanguage.BANGLA -> bn
        AppLanguage.HINDI -> hi
        AppLanguage.ENGLISH -> en
    }

    fun toggleFlashlight(turnOn: Boolean): DeviceActionResult {
        return try {
            val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return DeviceActionResult(
                false,
                msg(
                    "এই ডিভাইসে ফ্ল্যাশলাইট নেই।",
                    "इस डिवाइस में फ्लैशलाइट उपलब्ध नहीं है।",
                    "Flashlight is not available on this device."
                )
            )
            cameraManager.setTorchMode(cameraId, turnOn)
            DeviceActionResult(
                true,
                if (turnOn) {
                    msg("ফ্ল্যাশলাইট চালু করা হয়েছে।", "फ्लैशलाइट चालू कर दी गई है।", "Flashlight turned ON.")
                } else {
                    msg("ফ্ল্যাশলাইট বন্ধ করা হয়েছে।", "फ्लैशलाइट बंद कर दी गई है।", "Flashlight turned OFF.")
                }
            )
        } catch (e: Exception) {
            DeviceActionResult(
                false,
                e.localizedMessage ?: msg(
                    "ফ্ল্যাশলাইট চালু বা বন্ধ করা যায়নি।",
                    "फ्लैशलाइट बदली नहीं जा सकी।",
                    "Could not toggle flashlight."
                )
            )
        }
    }

    fun setAlarm(hour: Int, minute: Int, label: String): DeviceActionResult {
        return try {
            val h = hour.coerceIn(0, 23)
            val m = minute.coerceIn(0, 59)
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, h)
                putExtra(AlarmClock.EXTRA_MINUTES, m)
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Alarm" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            val formattedTime = "%02d:%02d".format(h, m)
            DeviceActionResult(
                true,
                msg(
                    "অ্যালার্ম সেট খোলা হয়েছে: $formattedTime",
                    "अलार्म सेट खोला गया: $formattedTime",
                    "Alarm prompt opened: $formattedTime"
                )
            )
        } catch (e: Exception) {
            DeviceActionResult(
                false,
                e.localizedMessage ?: msg(
                    "অ্যালার্ম অ্যাপ খোলা যায়নি।",
                    "अलार्म ऐप नहीं खुल सका।",
                    "Could not open alarm app."
                )
            )
        }
    }

    fun setTimer(seconds: Int, label: String): DeviceActionResult {
        return try {
            val safeSeconds = seconds.coerceIn(5, 86_400)
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Timer" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            DeviceActionResult(
                true,
                msg(
                    "টাইমার শুরু খোলা হয়েছে: $safeSeconds সেকেন্ড",
                    "टाइमर शुरू खोला गया: $safeSeconds सेकंड",
                    "Timer prompt opened: ${safeSeconds}s"
                )
            )
        } catch (e: Exception) {
            DeviceActionResult(
                false,
                e.localizedMessage ?: msg(
                    "টাইমার অ্যাপ খোলা যায়নি।",
                    "टाइमर ऐप नहीं खुल सका।",
                    "Could not open timer app."
                )
            )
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
            return DeviceActionResult(
                false,
                msg(
                    "কন্টাক্ট বা ফোন নম্বর পাওয়া যায়নি: $target",
                    "संपर्क या फ़ोन नंबर नहीं मिला: $target",
                    "Contact or phone number not found: $target"
                )
            )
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
                if (hasCallPerm) {
                    msg("কল করা হচ্ছে: $who", "कॉल किया जा रहा है: $who", "Calling: $who")
                } else {
                    msg("ডায়ালার খোলা হয়েছে: $who", "डायलर खोला गया: $who", "Opened dialer: $who")
                }
            )
        } catch (e: Exception) {
            DeviceActionResult(
                false,
                e.localizedMessage ?: msg(
                    "কল করা যায়নি।",
                    "कॉल नहीं हो सका।",
                    "Could not place call."
                )
            )
        }
    }

    fun sendSms(target: String, message: String): DeviceActionResult {
        val (resolvedNumber, contactName) = resolveContactNumber(target)
        val cleanMsg = message.trim()
        if (resolvedNumber.isBlank() || resolvedNumber.none { it.isDigit() }) {
            return DeviceActionResult(
                false,
                msg(
                    "সঠিক নম্বর বা কন্টাক্ট পাওয়া যায়নি: $target",
                    "सही नंबर या संपर्क नहीं मिला: $target",
                    "Valid number or contact not found: $target"
                )
            )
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
                return DeviceActionResult(
                    true,
                    msg(
                        "$who-কে এসএমএস পাঠানো হয়েছে।",
                        "$who को एसएमएस भेज दिया गया है।",
                        "SMS sent to $who."
                    )
                )
            }
        }
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(resolvedNumber)}")).apply {
                putExtra("sms_body", cleanMsg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(intent)
            DeviceActionResult(
                true,
                msg(
                    "মেসেজ অ্যাপে $who-এর জন্য বার্তা প্রস্তুত করা হয়েছে।",
                    "मैसेज ऐप में $who के लिए संदेश तैयार कर दिया गया है।",
                    "Prepared SMS draft for $who in Messages app."
                )
            )
        } catch (e: Exception) {
            DeviceActionResult(
                false,
                e.localizedMessage ?: msg(
                    "এসএমএস অ্যাপ খোলা যায়নি।",
                    "एसएमएस ऐप नहीं खुल सका।",
                    "Could not open SMS app."
                )
            )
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
            DeviceActionResult(
                true,
                msg(
                    "ইমেইল অ্যাপে খসড়া খোলা হয়েছে।",
                    "ईमेल ऐप में ड्राफ्ट खोला गया।",
                    "Opened draft in Email app."
                )
            )
        } catch (e: Exception) {
            DeviceActionResult(
                false,
                e.localizedMessage ?: msg(
                    "ইমেইল অ্যাপ খোলা যায়নি।",
                    "ईमेल ऐप नहीं खुल सका।",
                    "Could not open Email app."
                )
            )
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
            DeviceActionResult(
                true,
                msg(
                    "${choice.label}-এ \"$query\" খোলা হয়েছে।",
                    "${choice.label} में \"$query\" खोला गया।",
                    "Opened \"$query\" in ${choice.label}."
                )
            )
        } catch (e: Exception) {
            DeviceActionResult(
                false,
                e.localizedMessage ?: msg(
                    "মিউজিক অ্যাপ খোলা যায়নি।",
                    "म्यूज़िक ऐप नहीं खुल सका।",
                    "Could not open music app."
                )
            )
        }
    }

    fun listInstalledApps(query: String = ""): DeviceActionResult {
        val apps = queryLauncherApps()
        if (apps.isEmpty()) {
            return DeviceActionResult(
                false,
                msg(
                    "ইনস্টল করা অ্যাপের তালিকা পাওয়া যায়নি।",
                    "इंस्टॉल किए गए ऐप्स की सूची नहीं मिली।",
                    "Could not load installed apps."
                )
            )
        }
        val clean = query.trim().lowercase()
        val filtered = if (clean.isBlank()) apps else apps.filter { (label, pkg) ->
            label.lowercase().contains(clean) || pkg.lowercase().contains(clean)
        }
        val shown = filtered.take(35).joinToString(", ") { it.first }
        return if (shown.isBlank()) {
            DeviceActionResult(
                false,
                msg(
                    "\"$query\" নামে কোনো অ্যাপ পাওয়া যায়নি।",
                    "\"$query\" नाम का कोई ऐप नहीं मिला।",
                    "No app named \"$query\" was found."
                )
            )
        } else {
            DeviceActionResult(
                true,
                msg(
                    "ইনস্টল করা অ্যাপ (${filtered.size}): $shown",
                    "इंस्टॉल किए गए ऐप्स (${filtered.size}): $shown",
                    "Installed apps (${filtered.size}): $shown"
                )
            )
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
            .replace("খোলো", "")
            .replace("চালু করো", "")
            .replace("खोलो", "")
            .replace("चलाओ", "")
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
                return DeviceActionResult(
                    true,
                    msg("$rawQuery খোলা হয়েছে।", "$rawQuery खोला गया।", "Opened $rawQuery.")
                )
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
                return DeviceActionResult(
                    true,
                    msg("$label খোলা হয়েছে।", "$label खोला गया।", "Opened $label.")
                )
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
                    DeviceActionResult(
                        true,
                        msg("ম্যাপস খোলা হয়েছে।", "मैप्स खोला गया।", "Opened Maps.")
                    )
                }
                "camera" in key -> {
                    val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    DeviceActionResult(
                        true,
                        msg("ক্যামেরা খোলা হয়েছে।", "कैमरा खोला गया।", "Opened Camera.")
                    )
                }
                "clock" in key || "alarm" in key -> {
                    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    DeviceActionResult(
                        true,
                        msg("ঘড়ি ও অ্যালার্ম খোলা হয়েছে।", "घड़ी और अलार्म खोला गया।", "Opened Clock & Alarms.")
                    )
                }
                "setting" in key -> openSystemPanel("settings")
                key.startsWith("http://") || key.startsWith("https://") -> {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(raw)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    DeviceActionResult(
                        true,
                        msg("লিঙ্ক খোলা হয়েছে।", "लिंक खोला गया।", "Opened link.")
                    )
                }
                else -> {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(raw)}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appContext.startActivity(intent)
                    DeviceActionResult(
                        true,
                        msg("অনুসন্ধান খোলা হয়েছে: $raw", "खोज खोली गई: $raw", "Opened search: $raw")
                    )
                }
            }
        } catch (e: Exception) {
            DeviceActionResult(
                false,
                e.localizedMessage ?: msg(
                    "$target খোলা যায়নি।",
                    "$target नहीं खुल सका।",
                    "Could not open $target."
                )
            )
        }
    }

    private fun launchPackageOrUrl(packageName: String, fallbackUrl: String, label: String): DeviceActionResult {
        val pm = appContext.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName)
        return if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(launchIntent)
            DeviceActionResult(
                true,
                msg("$label খোলা হয়েছে।", "$label खोला गया।", "Opened $label.")
            )
        } else {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(webIntent)
            DeviceActionResult(
                true,
                msg("$label ওয়েবে খোলা হয়েছে।", "$label वेब पर खोला गया।", "Opened $label on web.")
            )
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
            DeviceActionResult(
                true,
                msg(
                    "$panel সেটিংস প্যানেল খোলা হয়েছে।",
                    "$panel सेटिंग्स पैनल खोला गया।",
                    "Opened $panel settings panel."
                )
            )
        } catch (e: Exception) {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { appContext.startActivity(fallback) }
            DeviceActionResult(
                true,
                msg(
                    "ডিভাইস সেটিংস খোলা হয়েছে।",
                    "डिवाइस सेटिंग्स खोली गईं।",
                    "Opened device settings."
                )
            )
        }
    }

    private fun notificationAccessMissingMsg(): String = msg(
        "নোটিফিকেশন অ্যাক্সেস এখনো চালু নয়। সেটিংস থেকে অনুমতি দিন।",
        "नोटिफिकेशन एक्सेस अभी चालू नहीं है। सेटिंग्स से अनुमति दें।",
        "Notification access is not enabled yet. Please enable it in Settings."
    )

    private fun accessibilityMissingMsg(): String = msg(
        "অ্যাক্সেসিবিলিটি সেবা এখনো চালু নয়। সেটিংস থেকে চালু করুন।",
        "एक्सेसिबिलिटी सेवा अभी चालू नहीं है। सेटिंग्स से चालू करें।",
        "Accessibility service is not enabled yet. Please enable it in Settings."
    )

    fun readRecentNotifications(filterApp: String = ""): DeviceActionResult {
        if (!MayaNotificationListenerService.isEnabled(appContext)) {
            return DeviceActionResult(false, notificationAccessMissingMsg())
        }
        val items = MayaNotificationListenerService.getRecent(filterApp, limit = 6)
        if (items.isEmpty()) {
            return DeviceActionResult(
                true,
                msg(
                    "এখন নতুন কোনো নোটিফিকেশন নেই।",
                    "अभी कोई नया नोटिफिकेशन नहीं है।",
                    "No recent notifications found."
                )
            )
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
            ?: return DeviceActionResult(false, accessibilityMissingMsg())
        val text = service.readVisibleText()
        return if (text.isBlank()) {
            DeviceActionResult(
                false,
                msg(
                    "বর্তমান পর্দায় পড়ার মতো কোনো লেখা পাওয়া যায়নি।",
                    "वर्तमान स्क्रीन पर पढ़ने योग्य कोई पाठ नहीं मिला।",
                    "No readable text found on current screen."
                )
            )
        } else {
            DeviceActionResult(true, text)
        }
    }

    fun captureScreenForVision(): Pair<DeviceActionResult, ByteArray?> {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, accessibilityMissingMsg()) to null
        val jpeg = service.captureScreenJpegBlocking()
        val text = service.readVisibleText()
        val msgText = buildString {
            if (jpeg != null) {
                append(
                    msg(
                        "পর্দার দৃশ্য নেওয়া হয়েছে (${jpeg.size / 1024} KB)। ",
                        "स्क्रीन दृश्य कैप्चर किया गया (${jpeg.size / 1024} KB)। ",
                        "Screen screenshot captured (${jpeg.size / 1024} KB). "
                    )
                )
            }
            if (text.isNotBlank()) {
                append(
                    msg(
                        "পর্দার উপাদান: $text",
                        "स्क्रीन के तत्व: $text",
                        "Screen elements: $text"
                    )
                )
            }
            if (jpeg == null && text.isBlank()) {
                append(
                    msg(
                        "পর্দার দৃশ্য পাওয়া যায়নি।",
                        "स्क्रीन कैप्चर उपलब्ध नहीं है।",
                        "Screen capture unavailable."
                    )
                )
            }
        }.trim()
        return DeviceActionResult(jpeg != null || text.isNotBlank(), msgText) to jpeg
    }

    fun tapOnScreen(label: String): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, accessibilityMissingMsg())
        val ok = service.tapByText(label)
        return if (ok) {
            DeviceActionResult(
                true,
                msg("\"$label\"-এ ট্যাপ করা হয়েছে।", "\"$label\" पर टैप किया गया।", "Tapped \"$label\".")
            )
        } else {
            DeviceActionResult(
                false,
                msg(
                    "পর্দায় \"$label\" লেখাটি পাওয়া যায়নি। পর্দার দৃশ্য বা @x,y অবস্থান দেখে tap_at ব্যবহার করুন।",
                    "स्क्रीन पर \"$label\" नहीं मिला। दृश्य या @x,y निर्देशांक देखकर tap_at उपयोग करें।",
                    "Could not find \"$label\" by text. Inspect @x,y positions from see_screen/read_screen and use tap_at(x, y)."
                )
            )
        }
    }

    fun tapAtCoordinates(normX: Int, normY: Int): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, accessibilityMissingMsg())
        val ok = service.tapAtNormalized(normX, normY)
        return if (ok) {
            DeviceActionResult(
                true,
                msg(
                    "পর্দার ($normX, $normY) স্থানে ট্যাপ করা হয়েছে।",
                    "स्क्रीन पर ($normX, $normY) पर टैप किया गया।",
                    "Tapped screen at ($normX, $normY)."
                )
            )
        } else {
            DeviceActionResult(
                false,
                msg(
                    "($normX, $normY) স্থানে ট্যাপ করা যায়নি।",
                    "($normX, $normY) पर टैप नहीं हो सका।",
                    "Could not tap at ($normX, $normY)."
                )
            )
        }
    }

    fun longPressAtCoordinates(normX: Int, normY: Int): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, accessibilityMissingMsg())
        val ok = service.longPressAtNormalized(normX, normY)
        return if (ok) {
            DeviceActionResult(
                true,
                msg(
                    "পর্দার ($normX, $normY) স্থানে চেপে ধরা হয়েছে।",
                    "स्क्रीन पर ($normX, $normY) पर लॉन्ग प्रेस किया गया।",
                    "Long-pressed screen at ($normX, $normY)."
                )
            )
        } else {
            DeviceActionResult(
                false,
                msg(
                    "($normX, $normY) স্থানে চেপে ধরা যায়নি।",
                    "($normX, $normY) पर लॉन्ग प्रेस नहीं हो सका।",
                    "Could not long-press at ($normX, $normY)."
                )
            )
        }
    }

    fun longPressOnScreen(label: String): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, accessibilityMissingMsg())
        val ok = service.longPressByText(label)
        return if (ok) {
            DeviceActionResult(
                true,
                msg(
                    "\"$label\"-এ চেপে ধরা হয়েছে।",
                    "\"$label\" पर लॉन्ग प्रेस किया गया।",
                    "Long-pressed \"$label\"."
                )
            )
        } else {
            DeviceActionResult(
                false,
                msg(
                    "পর্দায় \"$label\" উপাদানটি পাওয়া যায়নি।",
                    "स्क्रीन पर \"$label\" तत्व नहीं मिला।",
                    "Could not find \"$label\" element on screen."
                )
            )
        }
    }

    fun typeOnScreen(text: String, targetFieldHint: String = "", submit: Boolean = false): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, accessibilityMissingMsg())
        val ok = service.typeText(text, targetFieldHint, submit)
        return if (ok) {
            DeviceActionResult(
                true,
                msg(
                    "পর্দায় লেখা হয়েছে: ${text.take(40)}",
                    "स्क्रीन पर लिखा गया: ${text.take(40)}",
                    "Typed on screen: ${text.take(40)}"
                )
            )
        } else {
            DeviceActionResult(
                false,
                msg(
                    "পর্দায় লেখার মতো কোনো ঘর পাওয়া যায়নি।",
                    "स्क्रीन पर लिखने के लिए कोई इनपुट बॉक्स नहीं मिला।",
                    "No editable input box found on screen."
                )
            )
        }
    }

    fun performSystemNavigation(action: String): DeviceActionResult {
        val service = MayaAccessibilityService.getInstance()
            ?: return DeviceActionResult(false, accessibilityMissingMsg())
        val clean = action.trim().lowercase()
        val ok = when {
            "scroll down" in clean || "scroll forward" in clean || "swipe down" in clean -> service.swipeDirection("down") || service.scrollScreen(forward = true)
            "scroll up" in clean || "scroll back" in clean || "swipe up" in clean -> service.swipeDirection("up") || service.scrollScreen(forward = false)
            "swipe left" in clean || "scroll left" in clean -> service.swipeDirection("left")
            "swipe right" in clean || "scroll right" in clean -> service.swipeDirection("right")
            else -> service.performGlobalNavigation(clean)
        }
        return if (ok) {
            DeviceActionResult(
                true,
                msg(
                    "সিস্টেম কাজ \"$action\" সম্পন্ন হয়েছে।",
                    "सिस्टम कार्य \"$action\" पूरा हुआ।",
                    "System action \"$action\" executed."
                )
            )
        } else {
            DeviceActionResult(
                false,
                msg(
                    "সিস্টেম কাজ \"$action\" করা যায়নি।",
                    "सिस्टम कार्य \"$action\" नहीं हो सका।",
                    "Could not execute system action \"$action\"."
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun getCurrentLocationSummary(): DeviceActionResult {
        val hasFine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            return DeviceActionResult(
                false,
                msg(
                    "লোকেশন অনুমতি দেওয়া নেই।",
                    "लोकेशन की अनुमति नहीं दी गई है।",
                    "Location permission is not granted."
                )
            )
        }
        return runCatching {
            val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            val loc = providers.firstNotNullOfOrNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
            if (loc != null) {
                val coords = "%.4f, %.4f".format(loc.latitude, loc.longitude)
                DeviceActionResult(
                    true,
                    msg(
                        "অবস্থান: $coords",
                        "स्थान निर्देशांक: $coords",
                        "Coordinates: $coords"
                    )
                )
            } else {
                DeviceActionResult(
                    false,
                    msg(
                        "এখন অবস্থান পাওয়া যাচ্ছে না।",
                        "अभी स्थान उपलब्ध नहीं है।",
                        "Location fix is currently unavailable."
                    )
                )
            }
        }.getOrElse {
            DeviceActionResult(
                false,
                it.localizedMessage ?: msg(
                    "অবস্থান পড়া যায়নি।",
                    "स्थान पढ़ा नहीं जा सका।",
                    "Could not read location."
                )
            )
        }
    }
}
