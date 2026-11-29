package com.bangla.voiceassistant

import java.util.Locale

class Command(val type: CommandType, val arg1: String = "", val arg2: String = "")

enum class CommandType {
    CALL,
    SMS,
    OPEN_APP,
    WIFI_ON,
    WIFI_OFF,
    BLUETOOTH_ON,
    BLUETOOTH_OFF,
    ALARM,
    VOLUME_UP,
    VOLUME_DOWN,
    VOLUME_MUTE,
    BRIGHTNESS_UP,
    BRIGHTNESS_DOWN,
    SCREENSHOT,
    TAKE_PHOTO,
    BACK,
    HOME,
    NOTIFICATIONS,
    FLASHLIGHT_ON,
    FLASHLIGHT_OFF,
    TIME,
    DATE,
    BATTERY,
    SEARCH,
    FALLBACK
}

object CommandParser {

    fun parse(raw: String): Command {
        val t = raw.trim().lowercase(Locale.getDefault())
        return when {
            hasAny(t, "স্ক্রিনশট", "screenshot") -> Command(CommandType.SCREENSHOT)
            hasAny(t, "ছবি তোল", "ছবি তুল", "ছবি নাও", "ছবি খঁট", "photo") -> Command(CommandType.TAKE_PHOTO)
            hasAny(t, "টর্চ", "ফ্ল্যাশলাইট", "torch", "flashlight") ->
                if (onOff(t)) Command(CommandType.FLASHLIGHT_ON) else Command(CommandType.FLASHLIGHT_OFF)
            hasAny(t, "ওয়াইফাই", "ওয়াই ফাই", "wifi", "wi-fi", "wi fi") ->
                if (onOff(t)) Command(CommandType.WIFI_ON) else Command(CommandType.WIFI_OFF)
            hasAny(t, "ব্লুটুথ", "bluetooth") ->
                if (onOff(t)) Command(CommandType.BLUETOOTH_ON) else Command(CommandType.BLUETOOTH_OFF)
            hasAny(t, "অ্যালার্ম", "alarm") -> alarm(t)
            hasAny(t, "ভলিউম", "সাউন্ড", "volume") -> volume(t)
            hasAny(t, "উজ্জ্বলতা", "ব্রাইটনেস", "brightness") -> brightness(t)
            hasAny(t, "মেসেজ", "এসএমএস", "sms", "message") -> sms(t)
            hasAny(t, "কল দাও", "কল কর", "ফোন কর", "call") -> call(t)
            hasAny(t, "সময় কত", "কটা বাজে", "what time") -> Command(CommandType.TIME)
            hasAny(t, "তারিখ", "আজ কী দিন", "date") -> Command(CommandType.DATE)
            hasAny(t, "ব্যাটারি", "battery", "চার্জ কত") -> Command(CommandType.BATTERY)
            hasAny(t, "নোটিফিকেশন", "notification") -> Command(CommandType.NOTIFICATIONS)
            hasAny(t, "হোম", "home", "মেইন স্ক্রিন") -> Command(CommandType.HOME)
            hasAny(t, "ব্যাক", "পেছনে যাও", "back") -> Command(CommandType.BACK)
            hasAny(t, "সার্চ", "খোঁজ", "search") ->
                Command(CommandType.SEARCH, after(t, "সার্চ করো", "সার্চ কর", "সার্চ", "খোঁজো", "খোঁজ", "search"))
            hasAny(t, "খোলো", "খুলো", "ওপেন", "open") -> Command(CommandType.OPEN_APP, openAppName(t))
            else -> Command(CommandType.FALLBACK, t)
        }
    }

    private fun call(t: String): Command =
        Command(
            CommandType.CALL,
            after(t, "কল দাও", "কল করো", "কল কর", "ফোন কর", "কল", "call")
                .removeSuffix("কে")
                .trim()
        )

    private fun sms(t: String): Command {
        val body = after(t, "মেসেজ পাঠাও", "এসএমএস পাঠাও", "মেসেজ দাও", "মেসেজ", "এসএমএস", "sms", "message")
        val idx = body.indexOf("কে ")
        return if (idx > 0) {
            Command(CommandType.SMS, body.substring(0, idx).trim(), body.substring(idx + 3).trim())
        } else {
            val parts = body.split(" ", limit = 2)
            Command(CommandType.SMS, parts[0], parts.getOrElse(1) { "" })
        }
    }

    private fun openAppName(t: String): String {
        val keys = arrayOf("অ্যাপ খোলো", "খোলো", "খুলো", "ওপেন করো", "ওপেন কর", "ওপেন", "open")
        val b = before(t, *keys)
        return if (b.isNotBlank()) b else after(t, *keys)
    }

    private fun alarm(t: String): Command {
        val digits = toEnglishDigits(t)
        val nums = Regex("\\d+").findAll(digits).map { it.value.toInt() }.toList()
        val hour = nums.getOrNull(0) ?: 7
        val minute = nums.getOrNull(1) ?: 0
        return Command(CommandType.ALARM, hour.toString(), minute.toString())
    }

    private fun volume(t: String): Command = when {
        hasAny(t, "বাড়াও", "বাড়ো", "জোরে", "up", "max") -> Command(CommandType.VOLUME_UP)
        hasAny(t, "ম্যুট", "চুপ", "mute", "সিলেন্ট", "ভলিউম বন্ধ", "সাউন্ড বন্ধ") -> Command(CommandType.VOLUME_MUTE)
        else -> Command(CommandType.VOLUME_DOWN)
    }

    private fun brightness(t: String): Command =
        if (hasAny(t, "বাড়াও", "বাড়ো", "up", "বেশি")) Command(CommandType.BRIGHTNESS_UP)
        else Command(CommandType.BRIGHTNESS_DOWN)

    private fun flashlight(t: String): Command =
        if (onOff(t)) Command(CommandType.FLASHLIGHT_ON) else Command(CommandType.FLASHLIGHT_OFF)

    private fun wifi(t: String): Command =
        if (onOff(t)) Command(CommandType.WIFI_ON) else Command(CommandType.WIFI_OFF)

    private fun bluetooth(t: String): Command =
        if (onOff(t)) Command(CommandType.BLUETOOTH_ON) else Command(CommandType.BLUETOOTH_OFF)

    private fun onOff(t: String): Boolean {
        val tk = t.split(Regex("\\s+"))
        if (tk.any { it == "অফ" || it == "বন্ধ" || it == "off" }) return false
        if (tk.any { it == "অন" || it == "চালু" || it == "on" }) return true
        return true
    }

    private fun hasAny(t: String, vararg keys: String): Boolean = keys.any { t.contains(it) }

    private fun after(t: String, vararg keys: String): String {
        for (k in keys) {
            val i = t.indexOf(k)
            if (i >= 0) return t.substring(i + k.length).trim()
        }
        return ""
    }

    private fun before(t: String, vararg keys: String): String {
        for (k in keys) {
            val i = t.indexOf(k)
            if (i > 0) return t.substring(0, i).trim()
        }
        return ""
    }

    private fun toEnglishDigits(s: String): String {
        val bn = "০১২৩৪৫৬৭৮৯"
        return s.map { c -> if (c in '০'..'৯') bn.indexOf(c).digitToChar() else c }.joinToString("")
    }
}
