package com.example.service

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.example.model.BatterySnapshot
import com.example.model.ConnectedAppUi
import java.net.URLEncoder

data class DeviceContactMatch(
    val name: String,
    val phone: String? = null,
    val email: String? = null,
)

class UltronDeviceController(private val context: Context) {

    fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun getBatterySnapshot(): BatterySnapshot {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val statusText = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            else -> "Ready"
        }
        return BatterySnapshot(pct, charging, tempTenths / 10f, statusText)
    }

    fun getMediaVolumeFraction(): Float {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max.toFloat()
    }

    fun setMediaVolumeFraction(fraction: Float) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).toInt()
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
    }

    fun canDrawOverlays(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(context) else true

    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun hasCallPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    fun hasContactsPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasAnswerCallsPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED
        } else false

    fun isBatteryUnrestricted(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isDeviceLocked(): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return km.isKeyguardLocked
    }

    /**
     * Searches real Android device contacts by display name (case-insensitive substring match)
     * for both phone number and email address. Requires READ_CONTACTS permission.
     */
    fun findDeviceContactByName(queryName: String): DeviceContactMatch? {
        if (!hasContactsPermission()) return null
        val target = queryName.trim().lowercase()
        if (target.isBlank()) return null

        var matchedName: String? = null
        var matchedPhone: String? = null
        var matchedEmail: String? = null

        // Phone lookup
        runCatching {
            val phoneProjection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                phoneProjection,
                "LOWER(${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}) LIKE ?",
                arrayOf("%$target%"),
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    matchedName = cursor.getString(0)
                    matchedPhone = cursor.getString(1)
                }
            }
        }

        // Email lookup
        runCatching {
            val emailProjection = arrayOf(
                ContactsContract.CommonDataKinds.Email.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Email.ADDRESS,
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                emailProjection,
                "LOWER(${ContactsContract.CommonDataKinds.Email.DISPLAY_NAME}) LIKE ?",
                arrayOf("%$target%"),
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    if (matchedName == null) matchedName = cursor.getString(0)
                    matchedEmail = cursor.getString(1)
                }
            }
        }

        val resolvedName = matchedName
        return if (resolvedName != null && (matchedPhone != null || matchedEmail != null)) {
            DeviceContactMatch(resolvedName, matchedPhone, matchedEmail)
        } else null
    }

    /**
     * Finds ANY launchable app installed on the device by spoken name.
     * Returns Pair(label, packageName) or null.
     */
    fun findInstalledAppByName(queryName: String): Pair<String, String>? {
        val clean = queryName.trim().lowercase()
        if (clean.isBlank()) return null
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        }.getOrDefault(emptyList())

        val mapped = apps.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val label = info.loadLabel(pm).toString().trim()
            if (label.isBlank()) null else label to pkg
        }
        return mapped.firstOrNull { (label, _) -> label.equals(clean, ignoreCase = true) }
            ?: mapped.firstOrNull { (label, pkg) ->
                label.lowercase().contains(clean) || clean.contains(label.lowercase()) ||
                    pkg.lowercase().contains(clean.replace(" ", ""))
            }
    }

    fun launchPackage(packageName: String, label: String): Result<String> = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: error("App not launchable")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        "Opened $label"
    }

    fun launchConnectedApp(app: ConnectedAppUi): Result<String> = runCatching {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            "Opened ${app.name}"
        } else {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(app.fallbackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
            "Opening ${app.name} via fallback"
        }
    }

    fun playYouTubeSearch(query: String): Result<String> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val ytAppIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
            setPackage("com.google.android.youtube")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(ytAppIntent)
        } catch (_: Exception) {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }
        "Playing YouTube search for \"$query\""
    }

    fun dialOrCall(phone: String, directIfPermitted: Boolean = true): Result<String> = runCatching {
        val clean = phone.filter { it.isDigit() || it == '+' }
        require(clean.isNotBlank()) { "No valid phone number" }
        val action = if (directIfPermitted && hasCallPermission()) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$clean")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        if (action == Intent.ACTION_CALL) "Calling $clean" else "Opening dialer for $clean"
    }

    fun launchWhatsApp(phone: String, isVideo: Boolean): Result<String> = runCatching {
        val digits = normalizeWhatsAppPhone(phone)
        val url = if (digits.isNotBlank()) "https://wa.me/$digits" else "https://api.whatsapp.com"
        startWhatsAppIntent(url)
        if (isVideo) "Opening WhatsApp for video call" else "Opening WhatsApp for voice call"
    }

    fun sendWhatsAppMessage(phone: String?, message: String, autoTapSend: Boolean = true): Result<String> = runCatching {
        val digits = normalizeWhatsAppPhone(phone.orEmpty())
        val encoded = URLEncoder.encode(message, "UTF-8")
        val url = if (digits.isNotBlank()) {
            "https://api.whatsapp.com/send?phone=$digits&text=$encoded"
        } else {
            "https://api.whatsapp.com/send?text=$encoded"
        }
        startWhatsAppIntent(url)
        if (autoTapSend && digits.isNotBlank()) {
            UltronAccessibilityService.enqueueActions(listOf(AutomationAction.TapSend))
        }
        if (digits.isNotBlank()) "WhatsApp chat opened with message: \"$message\""
        else "WhatsApp opened with message draft: \"$message\""
    }

    private fun startWhatsAppIntent(url: String) {
        val uri = Uri.parse(url)
        val waIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(waIntent)
            return
        } catch (_: Exception) {
        }
        val wabIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.whatsapp.w4b")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(wabIntent)
            return
        } catch (_: Exception) {
        }
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun normalizeWhatsAppPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        // Default 10-digit Indian mobile numbers to +91 for wa.me links
        return if (digits.length == 10) "91$digits" else digits
    }

    fun sendSms(phone: String?, body: String): Result<String> = runCatching {
        val clean = phone.orEmpty().filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$clean")).apply {
            putExtra("sms_body", body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        if (clean.isNotBlank()) "SMS drafted for $clean" else "SMS composer opened"
    }

    fun sendEmail(toEmail: String?, subject: String, body: String, autoTapSend: Boolean = true): Result<String> = runCatching {
        val uri = if (!toEmail.isNullOrBlank()) Uri.parse("mailto:$toEmail") else Uri.parse("mailto:")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (!toEmail.isNullOrBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(toEmail))
            }
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val gmailIntent = Intent(intent).apply { setPackage("com.google.android.gm") }
        try {
            context.startActivity(gmailIntent)
        } catch (_: Exception) {
            context.startActivity(intent)
        }
        if (autoTapSend && !toEmail.isNullOrBlank() && body.isNotBlank()) {
            UltronAccessibilityService.enqueueActions(listOf(AutomationAction.TapSend))
        }
        if (!toEmail.isNullOrBlank()) "Email opened for $toEmail" else "Email composer opened"
    }

    @SuppressLint("MissingPermission")
    fun answerRingingCall(): Result<String> = runCatching {
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasAnswerCallsPermission() && telecom != null) {
            runCatching {
                @Suppress("DEPRECATION")
                telecom.acceptRingingCall()
                return@runCatching "जी बॉस — Call pickup kar di!"
            }
        }
        // Fallback: Accessibility tap on Answer button
        if (UltronAccessibilityService.isConnected.value) {
            UltronAccessibilityService.enqueueActions(listOf(AutomationAction.TapAnswerCall))
            "जी बॉस — Answer button tap kar raha hoon"
        } else {
            error("Enable ANSWER_PHONE_CALLS or Accessibility Service to pick up calls hands-free")
        }
    }

    @SuppressLint("MissingPermission")
    fun endActiveCall(): Result<String> = runCatching {
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasAnswerCallsPermission() && telecom != null) {
            runCatching {
                @Suppress("DEPRECATION")
                val ended = telecom.endCall()
                if (ended) return@runCatching "जी बॉस — Call cut kar di!"
            }
        }
        // Fallback: Accessibility tap on End/Decline button
        if (UltronAccessibilityService.isConnected.value) {
            UltronAccessibilityService.enqueueActions(listOf(AutomationAction.TapEndCall))
            "जी बॉस — End / Decline button tap kar raha hoon"
        } else {
            error("Enable ANSWER_PHONE_CALLS or Accessibility Service to cut calls hands-free")
        }
    }

    fun setSystemTimer(minutes: Int, label: String = "ULTRON Timer"): Result<String> = runCatching {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Timer set for $minutes min"
    }

    fun setSystemAlarm(hour: Int, minute: Int, label: String = "ULTRON Alarm"): Result<String> = runCatching {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Alarm requested for %02d:%02d".format(hour, minute)
    }

    fun openSystemPanel(panel: String) {
        val intent = when (panel) {
            "wifi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_WIFI) else Intent(Settings.ACTION_WIFI_SETTINGS)
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "sound" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_VOLUME) else Intent(Settings.ACTION_SOUND_SETTINGS)
            "overlay" -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
            "assistant" -> Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
            "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            "battery" -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            "security" -> Intent(Settings.ACTION_SECURITY_SETTINGS)
            "app_info" -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            else -> Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun shareText(title: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun openUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
