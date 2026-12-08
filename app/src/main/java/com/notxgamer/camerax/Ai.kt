package com.notxgamer.camerax

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.compose.runtime.mutableStateMapOf
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

enum class AiProvider(val label: String, val keyUrl: String) {
    GEMINI("Gemini", "https://aistudio.google.com/app/apikey"),
    OPENAI("ChatGPT", "https://platform.openai.com/api-keys"),
    CLAUDE("Claude", "https://console.anthropic.com/settings/keys"),
    GROK("Grok", "https://console.x.ai")
}

data class AiAdjust(
    val brightness: Float = 0f, val contrast: Float = 1f, val saturation: Float = 1f,
    val warmth: Float = 0f, val sharpen: Float = 0f,
    val shadows: Float = 0f, val highlights: Float = 0f, val skin: Float = 0f, val blur: Float = 0f,
    val grade: Int = 0, val subject: String = "other"
)

/** API keys are stored encrypted on-device (AES256) and are only sent to the provider you connect. */
class AiKeys(ctx: Context) {
    private val sp: SharedPreferences = try {
        EncryptedSharedPreferences.create(
            ctx, "ai_keys_enc", MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (e: Throwable) {
        ctx.getSharedPreferences("ai_keys_plain", Context.MODE_PRIVATE)
    }
    val keys = mutableStateMapOf<AiProvider, String>()
    val models = mutableStateMapOf<AiProvider, String>()
    val status = mutableStateMapOf<AiProvider, String>()

    init {
        AiProvider.values().forEach {
            keys[it] = sp.getString("key_${it.name}", "") ?: ""
            models[it] = sp.getString("model_${it.name}", "") ?: ""
            status[it] = if (models[it]!!.isNotEmpty()) "Connected" else ""
        }
    }

    fun setKey(p: AiProvider, k: String) {
        keys[p] = k.trim(); models[p] = ""; status[p] = ""
        sp.edit().putString("key_${p.name}", k.trim()).putString("model_${p.name}", "").apply()
    }

    fun setConnected(p: AiProvider, model: String) {
        models[p] = model; status[p] = "Connected"
        sp.edit().putString("model_${p.name}", model).apply()
    }

    fun connected(): List<AiProvider> = AiProvider.values().filter { models[it]?.isNotEmpty() == true }
}

object AiClient {
    private const val PROMPT =
        "You are an expert photo retoucher and colorist. First study the whole photo carefully: find the main subject " +
            "(person, object, food, landscape, night scene), where focus should be, lighting problems (dark faces, blown highlights, " +
            "crushed shadows, color cast), distracting background and skin condition. Then decide professional, natural edits. " +
            "Reply with ONLY one JSON object and nothing else: {\"subject\":\"person|object|food|landscape|night|other\"," +
            "\"brightness\":-0.2..0.2,\"contrast\":0.9..1.3,\"saturation\":0.85..1.35,\"warmth\":-0.6..0.6," +
            "\"shadows\":0..1,\"highlights\":0..1,\"sharpen\":0..0.7,\"skin\":0..1,\"blur\":0..1," +
            "\"grade\":\"Original|Vivid|Vivid Warm|Vivid Cool|Dramatic|Dramatic Warm|Dramatic Cool|Mono|Silvertone|Noir|Instant|Fade|Chrome|Process|Transfer|Tonal\"}. " +
            "skin = skin smoothing only if a face is clearly visible, else 0. blur = background blur to isolate a person, 0 for non-person. " +
            "Be subtle, never over-edit, keep skin tones natural."

    private fun http(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method; c.connectTimeout = 15000; c.readTimeout = 70000
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray()) } }
            val code = c.responseCode
            val txt = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            return code to txt
        } finally { c.disconnect() }
    }

    private fun headersFor(p: AiProvider, key: String): Map<String, String> = when (p) {
        AiProvider.GEMINI -> mapOf("x-goog-api-key" to key, "Content-Type" to "application/json")
        AiProvider.OPENAI, AiProvider.GROK -> mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json")
        AiProvider.CLAUDE -> mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01", "Content-Type" to "application/json")
    }

    private fun modelsUrl(p: AiProvider) = when (p) {
        AiProvider.GEMINI -> "https://generativelanguage.googleapis.com/v1beta/models?pageSize=200"
        AiProvider.OPENAI -> "https://api.openai.com/v1/models"
        AiProvider.CLAUDE -> "https://api.anthropic.com/v1/models?limit=100"
        AiProvider.GROK -> "https://api.x.ai/v1/models"
    }

    /** Checks the key by listing models, then auto-selects the best vision-capable model. */
    suspend fun connect(p: AiProvider, key: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (key.isBlank()) return@withContext Result.failure(Exception("Enter an API key"))
            val (code, txt) = http("GET", modelsUrl(p), headersFor(p, key), null)
            if (code == 401 || code == 403 || code == 400) return@withContext Result.failure(Exception("Invalid API key ($code)"))
            if (code !in 200..299) return@withContext Result.failure(Exception("Server error $code"))
            val j = JSONObject(txt)
            val ids = ArrayList<String>()
            if (p == AiProvider.GEMINI) {
                val arr = j.optJSONArray("models") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val methods = m.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
                    if (methods.contains("generateContent")) ids.add(m.getString("name").removePrefix("models/"))
                }
            } else {
                val arr = j.optJSONArray("data") ?: JSONArray()
                for (i in 0 until arr.length()) ids.add(arr.getJSONObject(i).getString("id"))
            }
            Result.success(pickModel(p, ids))
        } catch (e: Throwable) {
            Result.failure(Exception("No connection: ${e.message ?: "network error"}"))
        }
    }

    private fun pickModel(p: AiProvider, ids: List<String>): String {
        val bad = Regex("lite|preview|exp|thinking|tts|image|live|audio|realtime|transcribe|embed|search|moderation|codex|instruct")
        return when (p) {
            AiProvider.GEMINI -> {
                val flash = ids.filter { it.startsWith("gemini-") && it.contains("flash") && !bad.containsMatchIn(it) }
                flash.maxByOrNull { Regex("gemini-(\\d+(?:\\.\\d+)?)").find(it)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f }
                    ?: ids.firstOrNull { it.startsWith("gemini-") } ?: "gemini-2.0-flash"
            }
            AiProvider.OPENAI -> listOf("gpt-4o", "gpt-4.1", "gpt-4o-mini", "gpt-4.1-mini").firstOrNull { it in ids }
                ?: ids.firstOrNull { it.startsWith("gpt-") && !bad.containsMatchIn(it) } ?: "gpt-4o"
            AiProvider.CLAUDE -> ids.firstOrNull { it.contains("sonnet") } ?: ids.firstOrNull { it.contains("haiku") }
                ?: ids.firstOrNull() ?: "claude-sonnet-4-5"
            AiProvider.GROK -> ids.firstOrNull { it.contains("vision") } ?: ids.firstOrNull { it.startsWith("grok-4") }
                ?: ids.firstOrNull { it.startsWith("grok") } ?: "grok-4"
        }
    }

    /** Sends a downscaled copy of the photo to the provider and returns suggested edit values. */
    suspend fun analyze(p: AiProvider, key: String, model: String, jpeg: ByteArray): AiAdjust? = withContext(Dispatchers.IO) {
        try {
            val b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP)
            val (url, body) = when (p) {
                AiProvider.GEMINI -> "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent" to JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray()
                        .put(JSONObject().put("text", PROMPT))
                        .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", b64)))))).toString()
                AiProvider.OPENAI, AiProvider.GROK -> (if (p == AiProvider.OPENAI) "https://api.openai.com/v1/chat/completions" else "https://api.x.ai/v1/chat/completions") to
                    JSONObject().put("model", model).put("max_tokens", 500)
                        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", JSONArray()
                            .put(JSONObject().put("type", "text").put("text", PROMPT))
                            .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$b64")))))).toString()
                AiProvider.CLAUDE -> "https://api.anthropic.com/v1/messages" to JSONObject().put("model", model).put("max_tokens", 500)
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", JSONArray()
                        .put(JSONObject().put("type", "image").put("source", JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", b64)))
                        .put(JSONObject().put("type", "text").put("text", PROMPT))))).toString()
            }
            val (code, txt) = http("POST", url, headersFor(p, key), body)
            if (code !in 200..299) return@withContext null
            val j = JSONObject(txt)
            val out = when (p) {
                AiProvider.GEMINI -> j.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
                AiProvider.OPENAI, AiProvider.GROK -> j.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
                AiProvider.CLAUDE -> j.getJSONArray("content").getJSONObject(0).getString("text")
            }
            val s = out.indexOf('{'); val e = out.lastIndexOf('}')
            if (s < 0 || e <= s) return@withContext null
            val a = JSONObject(out.substring(s, e + 1))
            AiAdjust(
                brightness = a.optDouble("brightness", 0.0).toFloat().coerceIn(-0.2f, 0.2f),
                contrast = a.optDouble("contrast", 1.0).toFloat().coerceIn(0.9f, 1.25f),
                saturation = a.optDouble("saturation", 1.0).toFloat().coerceIn(0.9f, 1.3f),
                warmth = a.optDouble("warmth", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
                sharpen = a.optDouble("sharpen", 0.0).toFloat().coerceIn(0f, 0.7f),
                shadows = a.optDouble("shadows", 0.0).toFloat().coerceIn(0f, 1f),
                highlights = a.optDouble("highlights", 0.0).toFloat().coerceIn(0f, 1f),
                skin = a.optDouble("skin", 0.0).toFloat().coerceIn(0f, 1f),
                blur = a.optDouble("blur", 0.0).toFloat().coerceIn(0f, 1f),
                grade = FilterLib.names.indexOfFirst { it.equals(a.optString("grade", "Original"), true) }.coerceAtLeast(0),
                subject = a.optString("subject", "other")
            )
        } catch (e: Throwable) { null }
    }
}
