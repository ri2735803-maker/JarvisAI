package com.jarvis.ai.system

import android.Manifest
import android.content.Context
import com.jarvis.ai.service.JarvisAccessibilityService
import android.provider.Settings
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

data class ActionExecutionResult(
    val cleanReply: String,
    val actionExecuted: Boolean,
    val statusMessage: String,
    val missingPermission: String? = null
)

class JarvisSystemController(private val context: Context) {

    private var isTorchOn = false

    fun parseAndExecute(rawAiReply: String): ActionExecutionResult {
        val regex = Regex("""\[ACTION:([A-Z_]+)(?:\|([^\]]*))?\]""")
        val match = regex.find(rawAiReply)
        val cleanText = rawAiReply.replace(regex, "").trim()

        if (match == null) {
            return ActionExecutionResult(cleanText, false, "")
        }

        val actionType = match.groupValues[1].trim()
        val param = match.groupValues[2].trim()

        return when (actionType) {
            "OPEN_APP" -> openInstalledApp(cleanText, param)
            "TORCH" -> toggleFlashlight(cleanText, param)
            "VOLUME" -> adjustVolume(cleanText, param)
            "BRIGHTNESS" -> adjustBrightness(cleanText, param)
            "SETTINGS" -> openSystemSettings(cleanText, param)
            "YOUTUBE" -> searchAndPlayYouTube(cleanText, param)
            "TAP" -> performUiTap(cleanText, param)
            "TYPE" -> performUiType(cleanText, param)
            "SCROLL" -> performUiScroll(cleanText, param)
            "NAV" -> performUiNav(cleanText, param)
            "WHATSAPP" -> sendWhatsAppMessage(cleanText, param)
            "CALL" -> callContactOrNumber(cleanText, param)
            else -> ActionExecutionResult(cleanText, false, "Unknown action: $actionType")
        }
    }

    fun openInstalledApp(reply: String, appQuery: String): ActionExecutionResult {
        if (appQuery.isBlank()) return ActionExecutionResult(reply, false, "No app specified")
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val q = appQuery.lowercase().trim()

        val exact = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase().trim() == q
        }
        val partial = exact ?: apps.firstOrNull {
            val label = it.loadLabel(pm).toString().lowercase()
            val pkg = it.activityInfo.packageName.lowercase()
            label.contains(q) || q.contains(label) || pkg.contains(q.replace(" ", ""))
        }

        return if (partial != null) {
            val launchIntent = pm.getLaunchIntentForPackage(partial.activityInfo.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                ActionExecutionResult(reply, true, "Opened ${partial.loadLabel(pm)}")
            } else {
                ActionExecutionResult(reply, false, "Cannot launch ${partial.loadLabel(pm)}")
            }
        } else {
            ActionExecutionResult(reply, false, "App not found: $appQuery")
        }
    }

    fun toggleFlashlight(reply: String, stateParam: String): ActionExecutionResult {
        return try {
            val camManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = camManager.cameraIdList.firstOrNull { id ->
                camManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return ActionExecutionResult(reply, false, "No flash hardware found")

            val turnOn = when (stateParam.uppercase()) {
                "ON", "TRUE", "1" -> true
                "OFF", "FALSE", "0" -> false
                else -> !isTorchOn
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                camManager.setTorchMode(cameraId, turnOn)
                isTorchOn = turnOn
                ActionExecutionResult(reply, true, if (turnOn) "Flashlight ON" else "Flashlight OFF")
            } else {
                ActionExecutionResult(reply, false, "Torch requires Android 6.0+")
            }
        } catch (e: Exception) {
            ActionExecutionResult(reply, false, "Torch error: ${e.message}")
        }
    }

    fun adjustVolume(reply: String, levelParam: String): ActionExecutionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val p = levelParam.uppercase()
        when {
            p == "UP" || p == "INCREASE" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            p == "DOWN" || p == "DECREASE" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            p == "MUTE" || p == "SILENT" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
            p == "UNMUTE" -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
            p.toIntOrNull() != null -> {
                val pct = p.toInt().coerceIn(0, 100)
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (max * pct) / 100, AudioManager.FLAG_SHOW_UI)
            }
        }
        return ActionExecutionResult(reply, true, "Volume updated ($levelParam)")
    }

    fun adjustBrightness(reply: String, levelParam: String): ActionExecutionResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.System.canWrite(context)) {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            return ActionExecutionResult(reply, false, "Grant Modify System Settings permission", "WRITE_SETTINGS")
        }
        val pct = when (levelParam.uppercase()) {
            "MAX", "HIGH" -> 100
            "MEDIUM", "MID" -> 50
            "LOW", "MIN" -> 15
            else -> levelParam.toIntOrNull()?.coerceIn(5, 100) ?: 50
        }
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (255 * pct) / 100)
        return ActionExecutionResult(reply, true, "Brightness set to $pct%")
    }

    fun openSystemSettings(reply: String, section: String): ActionExecutionResult {
        val action = when (section.uppercase()) {
            "WIFI", "WI-FI" -> Settings.ACTION_WIFI_SETTINGS
            "BLUETOOTH" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "DISPLAY", "BRIGHTNESS" -> Settings.ACTION_DISPLAY_SETTINGS
            "BATTERY" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "SOUND", "VOLUME" -> Settings.ACTION_SOUND_SETTINGS
            "LOCATION", "GPS" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
        return ActionExecutionResult(reply, true, "Opened $section settings")
    }

    fun searchAndPlayYouTube(reply: String, query: String): ActionExecutionResult {
        if (query.isBlank()) return openInstalledApp(reply, "YouTube")
        return try {
            val mediaIntent = Intent("android.media.action.MEDIA_PLAY_FROM_SEARCH").apply {
                setPackage("com.google.android.youtube")
                putExtra("query", query)
                putExtra(android.app.SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(mediaIntent)
            ActionExecutionResult(reply, true, "Playing on YouTube: $query")
        } catch (_: Exception) {
            try {
                val searchIntent = Intent(Intent.ACTION_SEARCH).apply {
                    setPackage("com.google.android.youtube")
                    putExtra("query", query)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(searchIntent)
                ActionExecutionResult(reply, true, "Searching YouTube: $query")
            } catch (_: Exception) {
                val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com{Uri.encode(query)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
                ActionExecutionResult(reply, true, "Opened YouTube web search: $query")
            }
        }
    }

    fun callContactOrNumber(reply: String, target: String): ActionExecutionResult {
        if (target.isBlank()) return ActionExecutionResult(reply, false, "No contact or number provided")

        val simSlot = when {
            target.lowercase().contains("sim 2") || target.lowercase().contains("sim2") -> 1
            target.lowercase().contains("sim 1") || target.lowercase().contains("sim1") -> 0
            else -> -1
        }
        val cleanTarget = target.replace(Regex("(?i)\\b(on\\s+)?sim\\s*[12]\\b"), "").trim()

        val digitsOnly = cleanTarget.replace(Regex("[^0-9+]"), "")
        val phoneNumber = if (digitsOnly.length >= 3 && cleanTarget.none { it.isLetter() }) {
            digitsOnly
        } else {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                return ActionExecutionResult(reply, false, "Contacts permission required", Manifest.permission.READ_CONTACTS)
            }
            findContactNumberByName(cleanTarget)
        }

        if (phoneNumber.isNullOrBlank()) {
            return ActionExecutionResult(reply, false, "Contact not found: $cleanTarget")
        }

        val uri = Uri.parse("tel:${Uri.encode(phoneNumber)}")
        val hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        val intent = Intent(if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (simSlot in 0..1) {
                putExtra("com.android.phone.extra.slot", simSlot)
                putExtra("simSlot", simSlot)
            }
        }
        context.startActivity(intent)
        return ActionExecutionResult(
            reply,
            true,
            if (hasCallPerm) "Calling $cleanTarget ($phoneNumber)" else "Dialing $cleanTarget ($phoneNumber)",
            if (hasCallPerm) null else Manifest.permission.CALL_PHONE
        )
    }

    private fun findContactNumberByName(nameQuery: String): String? {
        val q = nameQuery.lowercase().trim()
        var cursor: Cursor? = null
        return try {
            cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )
            var partialMatch: String? = null
            while (cursor != null && cursor.moveToNext()) {
                val name = cursor.getString(0)?.lowercase()?.trim() ?: continue
                val number = cursor.getString(1)?.trim() ?: continue
                if (name == q) return number
                if (partialMatch == null && (name.contains(q) || q.contains(name))) {
                    partialMatch = number
                }
            }
            partialMatch
        } catch (_: Exception) {
            null
        } finally {
            cursor?.close()
        }
    }

    private fun ensureAccessibility(reply: String): JarvisAccessibilityService? {
        val svc = JarvisAccessibilityService.instance
        if (svc == null) {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
        return svc
    }

    private fun performUiTap(reply: String, target: String): ActionExecutionResult {
        val svc = ensureAccessibility(reply) ?: return ActionExecutionResult(
            "Please enable JARVIS AI in Accessibility settings first, Sir.", false, "ENABLE ACCESSIBILITY"
        )
        val ok = svc.clickByText(target)
        return ActionExecutionResult(reply, ok, if (ok) "TAPPED: ${target.uppercase()}" else "NOT FOUND: ${target.uppercase()}")
    }

    private fun performUiType(reply: String, text: String): ActionExecutionResult {
        val svc = ensureAccessibility(reply) ?: return ActionExecutionResult(
            "Please enable JARVIS AI in Accessibility settings first, Sir.", false, "ENABLE ACCESSIBILITY"
        )
        val ok = svc.typeText(text)
        return ActionExecutionResult(reply, ok, if (ok) "TYPED TEXT" else "NO INPUT FIELD")
    }

    private fun performUiScroll(reply: String, dir: String): ActionExecutionResult {
        val svc = ensureAccessibility(reply) ?: return ActionExecutionResult(
            "Please enable JARVIS AI in Accessibility settings first, Sir.", false, "ENABLE ACCESSIBILITY"
        )
        val down = !dir.uppercase().contains("UP")
        val ok = svc.scrollScreen(down)
        return ActionExecutionResult(reply, ok, if (ok) "SCROLLED" else "CANNOT SCROLL")
    }

    private fun performUiNav(reply: String, nav: String): ActionExecutionResult {
        val svc = ensureAccessibility(reply) ?: return ActionExecutionResult(
            "Please enable JARVIS AI in Accessibility settings first, Sir.", false, "ENABLE ACCESSIBILITY"
        )
        val ok = if (nav.uppercase().contains("HOME")) svc.performHome() else svc.performBack()
        return ActionExecutionResult(reply, ok, "NAV: ${nav.uppercase()}")
    }

    private fun sendWhatsAppMessage(reply: String, param: String): ActionExecutionResult {
        val parts = param.split("|", limit = 2)
        val target = parts.getOrNull(0)?.trim().orEmpty()
        val msg = parts.getOrNull(1)?.trim().orEmpty()
        val number = findContactPhoneNumber(target)?.replace(Regex("[^+0-9]"), "")
        return try {
            val encoded = android.net.Uri.encode(msg)
            val uri = if (!number.isNullOrBlank()) {
                android.net.Uri.parse("https://api.whatsapp.com/send?phone=$number&text=$encoded")
            } else {
                android.net.Uri.parse("https://api.whatsapp.com/send?phone=$number&text=$encoded")
            }
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            ActionExecutionResult(reply, true, "WHATSAPP: ${target.uppercase()}")
        } catch (_: Exception) {
            ActionExecutionResult(reply, false, "WHATSAPP FAILED")
        }
    }
}
