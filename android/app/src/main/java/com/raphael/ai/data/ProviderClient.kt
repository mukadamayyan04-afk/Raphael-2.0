package com.raphael.ai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ProviderResult(val text: String, val latencyMs: Long)

class ProviderClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(70, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun validate(provider: Provider, apiKey: String): List<String> = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "API key missing" }
        val url = provider.modelsUrl
            ?: throw UnsupportedOperationException("${provider.title} does not expose a documented model-list endpoint. Use Test connection to verify this key.")
        val request = Request.Builder().url(url).apply { provider.adapter.applyAuth(this, apiKey) }.get().build()
        execute(request, apiKey) { raw ->
            provider.adapter.parseModels(raw).takeIf { it.isNotEmpty() }
                ?: error("The provider returned no compatible model IDs.")
        }
    }

    /** This sends one real generation request and may consume provider quota or credits. */
    suspend fun test(provider: Provider, apiKey: String, model: String): ProviderResult =
        chat(provider, apiKey, model, "Reply with exactly: RAPHAEL_CONNECTION_OK")

    suspend fun chat(provider: Provider, apiKey: String, model: String, prompt: String): ProviderResult = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "API key missing" }
        require(model.isNotBlank()) { "Select a model for ${provider.title}" }
        val payload = provider.adapter.buildChatPayload(model, prompt)
        val request = Request.Builder().url(provider.adapter.chatUrl(provider, model))
            .apply { provider.adapter.applyAuth(this, apiKey) }
            .post(payload.toString().toRequestBody(jsonType)).build()
        val start = System.nanoTime()
        val output = execute(request, apiKey, provider.adapter::parseChatResponse)
        ProviderResult(output, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start))
    }

    private fun <T> execute(request: Request, apiKey: String, parse: (String) -> T): T {
        try {
            http.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val message = runCatching {
                        val obj = JSONObject(body)
                        obj.optJSONObject("error")?.optString("message") ?: obj.optString("message")
                    }.getOrNull().orEmpty().replace(apiKey, "[REDACTED]")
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
        } catch (e: IOException) {
            throw IllegalStateException("Network/timeout error: ${e.message ?: "Could not reach provider"}", e)
        }
    }
}
