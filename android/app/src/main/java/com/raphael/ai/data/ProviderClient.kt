package com.raphael.ai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ProviderResult(val text: String, val latencyMs: Long)

class ProviderClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(70, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun validate(provider: Provider, apiKey: String): List<String> = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "API key missing" }
        val url = provider.modelsUrl ?: return@withContext listOf(provider.defaultModel)
        val request = Request.Builder().url(url).apply { auth(provider, apiKey) }.get().build()
        execute(request) { raw ->
            val root = JSONObject(raw)
            val data = root.optJSONArray("data") ?: root.optJSONArray("models")
            val names = mutableListOf<String>()
            if (data != null) {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id").ifBlank { item.optString("name") }
                    if (id.isNotBlank()) names.add(id)
                }
            }
            if (provider.protocol == Provider.Protocol.GEMINI) {
                val models = root.optJSONArray("models")
                if (models != null) for (i in 0 until models.length()) {
                    val id = models.optJSONObject(i)?.optString("name").orEmpty().removePrefix("models/")
                    if (id.isNotBlank() && id.contains("generateContent")) names.add(id)
                }
            }
            if (names.isEmpty()) listOf(provider.defaultModel).filter { it.isNotBlank() } else names.distinct()
        }
    }

    suspend fun test(provider: Provider, apiKey: String, model: String): ProviderResult =
        chat(provider, apiKey, model, "Reply with exactly: RAPHAEL_CONNECTION_OK")

    suspend fun chat(provider: Provider, apiKey: String, model: String, prompt: String): ProviderResult = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "API key missing" }
        require(model.isNotBlank()) { "Select a model for " + provider.title }
        val payload = when (provider.protocol) {
            Provider.Protocol.GEMINI -> JSONObject().put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
            ))
            Provider.Protocol.ANTHROPIC -> JSONObject().put("model", model).put("max_tokens", 700)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            Provider.Protocol.OPENAI, Provider.Protocol.APINEX -> JSONObject().put("model", model)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
                .put("stream", false)
        }
        val url = when (provider.protocol) {
            Provider.Protocol.GEMINI -> provider.chatUrl + "/" + model.removePrefix("models/") + ":generateContent"
            else -> provider.chatUrl
        }
        val request = Request.Builder().url(url).apply { auth(provider, apiKey) }
            .post(payload.toString().toRequestBody(jsonType)).build()
        val start = System.nanoTime()
        val text = execute(request) { raw ->
            val obj = JSONObject(raw)
            val output = when (provider.protocol) {
                Provider.Protocol.GEMINI -> obj.optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")
                Provider.Protocol.ANTHROPIC -> obj.optJSONArray("content")?.optJSONObject(0)?.optString("text")
                Provider.Protocol.OPENAI, Provider.Protocol.APINEX -> obj.optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")?.optString("content")
            }
            output?.takeIf { it.isNotBlank() } ?: error("Provider returned no text. Verify model access and response format.")
        }
        ProviderResult(text, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start))
    }

    private fun Request.Builder.auth(provider: Provider, key: String): Request.Builder = when (provider.protocol) {
        Provider.Protocol.GEMINI -> addHeader("x-goog-api-key", key)
        Provider.Protocol.ANTHROPIC -> addHeader("x-api-key", key).addHeader("anthropic-version", "2023-06-01")
        Provider.Protocol.OPENAI, Provider.Protocol.APINEX -> addHeader("Authorization", "Bearer " + key)
    }

    private fun <T> execute(request: Request, parse: (String) -> T): T {
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching {
                    val obj = JSONObject(body)
                    obj.optJSONObject("error")?.optString("message")
                        ?: obj.optString("message")
                }.getOrNull().orEmpty()
                val category = when (response.code) {
                    401, 403 -> "Authentication/permission error"
                    429 -> "Rate limit or quota reached"
                    in 500..599 -> "Provider server error"
                    else -> "Request rejected"
                }
                throw IllegalStateException("$category (HTTP ${response.code}): ${message.ifBlank { "Check key, quota and model access." }}")
            }
            return parse(body)
        }
    }
}
