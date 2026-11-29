package com.bangla.voiceassistant

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object MistralClient {

    fun askBlocking(context: android.content.Context, question: String): String? {
        val key = context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
            .getString("mistral_key", "")
            ?: return null
        if (key.isBlank()) return null

        var connection: HttpURLConnection? = null
        return try {
            connection = URL("https://api.mistral.ai/v1/chat/completions")
                .openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Authorization", "Bearer $key")
            connection.setRequestProperty("Content-Type", "application/json")
            connection.connectTimeout = 15000
            connection.readTimeout = 30000
            connection.doOutput = true

            val systemPrompt = "তুমি একজন বাংলা ভয়েস অ্যাসিস্ট্যান্ট। " +
                "সংক্ষেপে, বাংলায় এবং কথ্য ভাষায় উত্তর দাও, কারণ উত্তরটা ভয়েসে পড়ে শোনানো হবে।"
            val body = JSONObject()
                .put("model", "mistral-small-latest")
                .put(
                    "messages",
                    JSONArray()
                        .put(JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(JSONObject().put("role", "user").put("content", question))
                )

            connection.outputStream.use { out ->
                out.write(body.toString().toByteArray(Charsets.UTF_8))
            }

            val code = connection.responseCode
            val text = if (code in 200..299) {
                connection.inputStream.bufferedReader().readText()
            } else {
                connection.errorStream?.bufferedReader()?.readText()
            }
            if (code in 200..299 && text != null) {
                JSONObject(text)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .trim()
            } else {
                null
            }
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
