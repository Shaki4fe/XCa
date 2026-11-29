package com.bangla.voiceassistant

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.telephony.SmsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ActionExecutor(private val context: Context) {

    suspend fun execute(command: Command): String = withContext(Dispatchers.Default) {
        try {
            when (command.type) {
                CommandType.CALL -> call(command.arg1)
                CommandType.SMS -> sendSms(command.arg1, command.arg2)
                CommandType.OPEN_APP -> openApp(command.arg1)
                CommandType.WIFI_ON -> wifi(true)
                CommandType.WIFI_OFF -> wifi(false)
                CommandType.BLUETOOTH_ON -> bluetooth(true)
                CommandType.BLUETOOTH_OFF -> bluetooth(false)
                CommandType.ALARM -> setAlarm(command.arg1.toIntOrNull() ?: 7, command.arg2.toIntOrNull() ?: 0)
                CommandType.VOLUME_UP -> volume(true)
                CommandType.VOLUME_DOWN -> volume(false)
                CommandType.VOLUME_MUTE -> mute()
                CommandType.BRIGHTNESS_UP -> brightness(true)
                CommandType.BRIGHTNESS_DOWN -> brightness(false)
                CommandType.SCREENSHOT -> screenshot()
                CommandType.TAKE_PHOTO -> takePhoto()
                CommandType.BACK -> global(AccessibilityService.GLOBAL_ACTION_BACK)
                CommandType.HOME -> global(AccessibilityService.GLOBAL_ACTION_HOME)
                CommandType.NOTIFICATIONS -> global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                CommandType.FLASHLIGHT_ON -> torch(true)
                CommandType.FLASHLIGHT_OFF -> torch(false)
                CommandType.TIME -> currentTime()
                CommandType.DATE -> currentDate()
                CommandType.BATTERY -> batteryLevel()
                CommandType.SEARCH -> webSearch(command.arg1)
                CommandType.FALLBACK -> fallback(command.arg1)
            }
        } catch (e: Exception) {
            "কাজটা করতে সমস্যা হয়েছে: ${e.message ?: "অজানা কারণ"}"
        }
    }

    private fun call(name: String): String {
        if (name.isBlank()) {
            context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "ডায়ালার খুলে দিয়েছি।"
        }
        val number = findContactNumber(name)
            ?: return "\u201C$name\u201D নামে কোনো নম্বর পাইনি।"
        context.startActivity(
            Intent(Intent.ACTION_CALL, Uri.parse("tel:$number"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "$name কে কল করছি।"
    }

    private fun sendSms(name: String, message: String): String {
        if (name.isBlank() || message.isBlank()) {
            return "কে পাঠাবো আর কী পাঠাবো, দুটোই বলুন — যেমন: রাহিমকে মেসেজ পাঠাও কাল আসবো।"
        }
        val number = findContactNumber(name)
            ?: return "\u201C$name\u201D নামে কোনো নম্বর পাইনি।"
        val sm = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        val parts = sm.divideMessage(message)
        if (parts.size == 1) {
            sm.sendTextMessage(number, null, message, null, null)
        } else {
            sm.sendMultipartTextMessage(number, null, parts, null, null)
        }
        return "$name কে মেসেজ পাঠিয়েছি।"
    }

    private fun openApp(name: String): String {
        if (name.isBlank()) return "কোন অ্যাপ খুলবো, সেটা বলুন।"
        val pm = context.packageManager
        for (app in pm.getInstalledApplications(0)) {
            val label = pm.getApplicationLabel(app).toString()
            if (label.equals(name, ignoreCase = true) || label.contains(name, ignoreCase = true)) {
                val launch = pm.getLaunchIntentForPackage(app.packageName) ?: continue
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return "$label খুলে দিয়েছি।"
            }
        }
        return "\u201C$name\u201D নামে কোনো অ্যাপ পাইনি।"
    }

    private fun wifi(on: Boolean): String {
        val intent = if (Build.VERSION.SDK_INT >= 29) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return if (on) "ওয়াইফাই প্যানেল খুলেছি — এক টোকায় অন করে দিন।"
        else "ওয়াইফাই প্যানেল খুলেছি — এক টোকায় অফ করে দিন।"
    }

    private fun bluetooth(on: Boolean): String {
        val intent = if (Build.VERSION.SDK_INT >= 29) {
            Intent(Settings.Panel.ACTION_BLUETOOTH)
        } else {
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return "ব্লুটুথ প্যানেল খুলে দিয়েছি — সেখানে ${if (on) "অন" else "অফ"} করে দিন।"
    }

    private fun setAlarm(hour: Int, minute: Int): String {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return "$hour টা $minute মিনিটে অ্যালার্ম সেট করেছি।"
    }

    private fun volume(up: Boolean): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            0
        )
        return if (up) "ভলিউম বাড়ালাম।" else "ভলিউম কমালাম।"
    }

    private fun mute(): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
        return "সাউন্ড ম্যুট করে দিয়েছি।"
    }

    private fun brightness(up: Boolean): String {
        if (!Settings.System.canWrite(context)) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return "উজ্জ্বলতা বদলানোর অনুমতি দিতে সেটিংস খুলেছি — Allow করে দিন।"
        }
        val current = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        val next = (if (up) current + 50 else current - 50).coerceIn(10, 255)
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, next)
        return if (up) "উজ্জ্বলতা বাড়িয়েছি।" else "উজ্জ্বলতা কমিয়েছি।"
    }

    private fun takePhoto(): String {
        context.startActivity(
            Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "ক্যামেরা খুলে দিয়েছি — ছবি তুলে নিন।"
    }

    private fun global(action: Int): String =
        if (AssistantAccessibilityService.performGlobal(action)) "ঠিক আছে।"
        else "আগে অ্যাপের অ্যাকসেসিবিলিটি সার্ভিসটা চালু করুন।"

    private fun screenshot(): String =
        if (Build.VERSION.SDK_INT >= 28 &&
            AssistantAccessibilityService.performGlobal(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
        ) "স্ক্রিনশট নিয়েছি।"
        else "স্ক্রিনশট নিতে অ্যাকসেসিবিলিটি সার্ভিস চালু করতে হবে।"

    private fun torch(on: Boolean): String {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull { cameraId ->
            cm.getCameraCharacteristics(cameraId).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return "এই ফোনে টর্চ নেই।"
        cm.setTorchMode(id, on)
        return if (on) "টর্চ অন করলাম।" else "টর্চ অফ করলাম।"
    }

    private fun currentTime(): String =
        "এখন " + SimpleDateFormat("h টা m মিনিট", Locale.getDefault()).format(Date())

    private fun currentDate(): String =
        "আজ " + SimpleDateFormat("EEEE, d MMMM yyyy", Locale("bn")).format(Date())

    private fun batteryLevel(): String {
        val intent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) "ব্যাটারিতে ${level * 100 / scale} শতাংশ আছে।"
        else "ব্যাটারির তথ্য পাচ্ছি না।"
    }

    private fun webSearch(query: String): String {
        if (query.isBlank()) return "কী খুঁজবো, সেটা বলুন।"
        context.startActivity(
            Intent(Intent.ACTION_WEB_SEARCH)
                .putExtra(android.app.SearchManager.QUERY, query)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return "\u201C$query\u201D খুঁজে দেখাচ্ছি।"
    }

    private suspend fun fallback(question: String): String = withContext(Dispatchers.IO) {
        MistralClient.askBlocking(context, question)
            ?: "এটার উত্তর দিতে পারছি না। অ্যাপে Mistral API কী দিলে সাধারণ প্রশ্নেরও উত্তর দিতে পারবো।"
    }

    private fun findContactNumber(name: String): String? {
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        context.contentResolver.query(
            uri,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
            arrayOf("%$name%"),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getString(0)
            }
        }
        return null
    }
}
