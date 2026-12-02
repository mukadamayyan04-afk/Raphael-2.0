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

class ProviderClient {
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).callTimeout(70, TimeUnit.SECONDS).build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    suspend fun test(provider: Provider, apiKey: String): String = withContext(Dispatchers.IO) {
        if (provider == Provider.PERPLEXITY) {
            val probe = JSONObject().put("model", "sonar").put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "Reply only OK")))
            val request = Request.Builder().url(provider.modelsUrl).apply { auth(provider, apiKey) }
                .post(probe.toString().toRequestBody(jsonType)).build()
            execute(request) { body ->
                val content = JSONObject(body).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                if (content.isNullOrBlank()) error("Provider responded without a chat result") else "Connected — chat request verified"
            }
        } else {
            val url = if (provider.kind == Provider.Kind.GEMINI) provider.modelsUrl + "?key=" + apiKey else provider.modelsUrl
            val req = Request.Builder().url(url).apply { auth(provider, apiKey) }.get().build()
            execute(req) { body ->
                if (provider.kind == Provider.Kind.GEMINI) "Connected — model catalogue reachable" else {
                    val obj = JSONObject(body)
                    val count = obj.optJSONArray("data")?.length() ?: obj.optJSONArray("models")?.length() ?: 0
                    "Connected — " + count + " model entries returned"
                }
            }
        }
    }
    suspend fun chat(provider: Provider, apiKey: String, model: String, prompt: String): String = withContext(Dispatchers.IO) {
        require(model.isNotBlank()) { "Select or enter a model for " + provider.title }
        val body = when (provider.kind) {
            Provider.Kind.GEMINI -> JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            Provider.Kind.ANTHROPIC -> JSONObject().put("model", model).put("max_tokens", 700).put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            else -> JSONObject().put("model", model).put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        }
        val url = when (provider.kind) {
            Provider.Kind.GEMINI -> "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent"
            Provider.Kind.ANTHROPIC -> "https://api.anthropic.com/v1/messages"
            else -> provider.modelsUrl.removeSuffix("/models").removeSuffix("/chat/completions") + "/chat/completions"
        }
        val req = Request.Builder().url(url).apply { auth(provider, apiKey) }.post(body.toString().toRequestBody(jsonType)).build()
        execute(req) { raw ->
            val obj = JSONObject(raw)
            val text = when (provider.kind) {
                Provider.Kind.GEMINI -> obj.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")
                Provider.Kind.ANTHROPIC -> obj.optJSONArray("content")?.optJSONObject(0)?.optString("text")
                else -> obj.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
            }
            text?.takeIf { it.isNotBlank() } ?: error("Provider returned no text. Check model access and response format.")
        }
    }
    private fun Request.Builder.auth(provider: Provider, key: String): Request.Builder = when (provider.kind) {
        Provider.Kind.GEMINI -> addHeader("x-goog-api-key", key)
        Provider.Kind.ANTHROPIC -> addHeader("x-api-key", key).addHeader("anthropic-version", "2023-06-01")
        else -> addHeader("Authorization", "Bearer " + key)
    }
    private fun <T> execute(request: Request, parse: (String) -> T): T {
        http.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull().orEmpty()
                throw IllegalStateException("HTTP " + response.code + ": " + detail.ifBlank { "Request failed. Check key, quota, model and provider access." })
            }
            return parse(body)
        }
    }
}
