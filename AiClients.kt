package com.optomaster.myra

import android.content.Context
import android.media.MediaPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

class AiClients(private val context: Context) {
    private val http = OkHttpClient.Builder()
        .callTimeout(45, TimeUnit.SECONDS).build()
    private val prefs = SecurePrefs(context)

    suspend fun askGemini(prompt: String): String = withContext(Dispatchers.IO) {
        val key = prefs.get("gemini_key")
        if (key.isBlank()) return@withContext "Gemini API key set nahi hai. Settings mein add karein."
        val body = JSONObject().put("contents", JSONArray().put(
            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
        )).toString()
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$key")
            .post(body.toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) return@withContext "Gemini error ${response.code}: ${raw.take(500)}"
            val json = JSONObject(raw)
            json.optJSONArray("candidates")?.optJSONObject(0)
                ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)
                ?.optString("text") ?: "Mujhe jawab nahi mila."
        }
    }

    suspend fun speakElevenLabs(text: String) = withContext(Dispatchers.IO) {
        val key = prefs.get("eleven_key")
        val voiceId = prefs.get("voice_id")
        if (key.isBlank() || voiceId.isBlank()) throw IllegalStateException("ElevenLabs API key aur Voice ID Settings mein add karein.")
        val payload = JSONObject()
            .put("text", text.take(4500))
            .put("model_id", "eleven_multilingual_v2")
            .put("voice_settings", JSONObject().put("stability", 0.48).put("similarity_boost", 0.78))
            .toString()
        val req = Request.Builder()
            .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
            .addHeader("xi-api-key", key)
            .addHeader("Accept", "audio/mpeg")
            .post(payload.toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("ElevenLabs error ${response.code}: ${response.body?.string()?.take(300)}")
            val file = File(context.cacheDir, "myra_voice.mp3")
            response.body?.byteStream()?.use { input -> file.outputStream().use { input.copyTo(it) } }
            withContext(Dispatchers.Main) {
                val player = MediaPlayer()
                player.setDataSource(file.absolutePath)
                player.setOnCompletionListener { it.release(); file.delete() }
                player.setOnErrorListener { mp, _, _ -> mp.release(); file.delete(); true }
                player.prepare()
                player.start()
            }
        }
    }
}
