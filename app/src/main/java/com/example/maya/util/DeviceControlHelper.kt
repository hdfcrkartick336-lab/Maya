package com.example.maya.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.maya.service.MayaAccessibilityService
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class DeviceActionResult(val ok: Boolean, val message: String)

object DeviceControlHelper {

    fun isMicrophoneGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun isAccessibilityEnabled(context: Context): Boolean =
        MayaAccessibilityService.isEnabled(context)

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.contains(context.packageName)
    }

    fun openSystemSettings(context: Context): DeviceActionResult =
        launchIntent(context, Intent(Settings.ACTION_SETTINGS), "System Settings")

    fun openWifiSettings(context: Context): DeviceActionResult =
        launchIntent(context, Intent(Settings.ACTION_WIFI_SETTINGS), "Wi-Fi Settings")

    fun openDisplaySettings(context: Context): DeviceActionResult =
        launchIntent(context, Intent(Settings.ACTION_DISPLAY_SETTINGS), "Display Settings")

    fun openAccessibilitySettings(context: Context): DeviceActionResult =
        launchIntent(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), "Accessibility Settings")

    fun openNotificationListenerSettings(context: Context): DeviceActionResult =
        launchIntent(
            context,
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            "Notification Access"
        )

    fun openAppDetailsSettings(context: Context): DeviceActionResult =
        launchIntent(
            context,
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ),
            "Maya App Permissions"
        )

    fun openCamera(context: Context): DeviceActionResult =
        launchIntent(context, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Camera")

    fun openBrowser(context: Context): DeviceActionResult =
        launchIntent(
            context,
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")),
            "Browser"
        )

    fun openDialer(context: Context): DeviceActionResult =
        launchIntent(context, Intent(Intent.ACTION_DIAL), "Phone Dialer")

    fun openCalculator(context: Context): DeviceActionResult =
        launchIntent(
            context,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR),
            "Calculator"
        )

    fun openCalendar(context: Context): DeviceActionResult =
        launchIntent(
            context,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR),
            "Calendar"
        )

    fun openAlarms(context: Context): DeviceActionResult =
        launchIntent(context, Intent(AlarmClock.ACTION_SHOW_ALARMS), "Clock & Alarms")

    private fun launchIntent(context: Context, intent: Intent, label: String): DeviceActionResult {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            DeviceActionResult(true, "Opened $label")
        } catch (_: Exception) {
            DeviceActionResult(false, "Could not find an app for $label on this device.")
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun loadScaledBitmap(context: Context, uri: Uri, maxDimensionPx: Int = 1280): Bitmap? {
        return try {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null
            val largest = max(raw.width, raw.height)
            val scaled = if (largest > maxDimensionPx) {
                val ratio = maxDimensionPx.toFloat() / largest.toFloat()
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * ratio).toInt().coerceAtLeast(1),
                    (raw.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                raw
            }
            // Re-encode compactly if oversized for inline Gemini payloads (<20MB)
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            val bytes = out.toByteArray()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: scaled
        } catch (_: Exception) {
            null
        }
    }
}
