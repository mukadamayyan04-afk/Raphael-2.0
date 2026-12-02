package com.raphael.ai.data

import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/** Each provider owns an adapter. Shared base classes only remove duplicated wire-format code. */
interface ProviderAdapter {
    fun applyAuth(builder: Request.Builder, apiKey: String)
    fun buildChatPayload(model: String, prompt: String): JSONObject
    fun parseChatResponse(raw: String): String
    fun parseModels(raw: String): List<String>
    fun chatUrl(provider: Provider, model: String): String = provider.chatUrl
}

abstract class OpenAiCompatibleProviderAdapter : ProviderAdapter {
    override fun applyAuth(builder: Request.Builder, apiKey: String) {
        builder.header("Authorization", "Bearer $apiKey")
        addProviderHeaders(builder)
    }

    protected open fun addProviderHeaders(builder: Request.Builder) = Unit

    override fun buildChatPayload(model: String, prompt: String): JSONObject = JSONObject()
        .put("model", model)
        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
        .put("stream", false)

    override fun parseChatResponse(raw: String): String {
        val root = JSONObject(raw)
        val content = root.optJSONArray("choices")?.optJSONObject(0)
            ?.optJSONObject("message")?.opt("content")
        return when (content) {
            is String -> content
            is JSONArray -> (0 until content.length()).mapNotNull { index ->
                val item = content.optJSONObject(index) ?: return@mapNotNull null
                item.optString("text").takeIf { it.isNotBlank() }
            }.joinToString("\n")
            else -> ""
        }.takeIf { it.isNotBlank() } ?: error("Provider returned no text in choices[0].message.content")
    }

    override fun parseModels(raw: String): List<String> {
        val root = JSONObject(raw)
        val data = root.optJSONArray("data") ?: root.optJSONArray("models") ?: JSONArray()
        return (0 until data.length()).mapNotNull { index ->
            val item = data.optJSONObject(index) ?: return@mapNotNull null
            item.optString("id").ifBlank { item.optString("name") }.takeIf { it.isNotBlank() }
        }.distinct()
    }
}

object GeminiProviderAdapter : ProviderAdapter {
    override fun applyAuth(builder: Request.Builder, apiKey: String) { builder.header("x-goog-api-key", apiKey) }

    override fun buildChatPayload(model: String, prompt: String): JSONObject = JSONObject().put(
        "contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt))))
    )

    override fun parseChatResponse(raw: String): String {
        val parts = JSONObject(raw).optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
        return (0 until parts.length()).mapNotNull { parts.optJSONObject(it)?.optString("text") }
            .filter { it.isNotBlank() }.joinToString("\n")
            .takeIf { it.isNotBlank() } ?: error("Gemini returned no candidate text")
    }

    override fun parseModels(raw: String): List<String> {
        val models = JSONObject(raw).optJSONArray("models") ?: JSONArray()
        return (0 until models.length()).mapNotNull { index ->
            val item = models.optJSONObject(index) ?: return@mapNotNull null
            val methods = item.optJSONArray("supportedGenerationMethods") ?: JSONArray()
            val supported = (0 until methods.length()).any { methods.optString(it) == "generateContent" }
            item.optString("name").removePrefix("models/").takeIf { supported && it.isNotBlank() }
        }.distinct()
    }

    override fun chatUrl(provider: Provider, model: String): String =
        provider.chatUrl + "/" + model.removePrefix("models/") + ":generateContent"
}

object OpenAiProviderAdapter : OpenAiCompatibleProviderAdapter()
object OpenRouterProviderAdapter : OpenAiCompatibleProviderAdapter() {
    override fun addProviderHeaders(builder: Request.Builder) {
        builder.header("X-Title", "Raphael 2.0")
    }
}
object GroqProviderAdapter : OpenAiCompatibleProviderAdapter()

object AnthropicProviderAdapter : ProviderAdapter {
    override fun applyAuth(builder: Request.Builder, apiKey: String) {
        builder.header("x-api-key", apiKey).header("anthropic-version", "2023-06-01")
    }

    override fun buildChatPayload(model: String, prompt: String): JSONObject = JSONObject()
        .put("model", model).put("max_tokens", 700)
        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))

    override fun parseChatResponse(raw: String): String {
        val blocks = JSONObject(raw).optJSONArray("content") ?: JSONArray()
        return (0 until blocks.length()).mapNotNull { index ->
            val block = blocks.optJSONObject(index) ?: return@mapNotNull null
            if (block.optString("type") == "text") block.optString("text").takeIf { it.isNotBlank() } else null
        }.joinToString("\n").takeIf { it.isNotBlank() } ?: error("Anthropic returned no text content block")
    }

    override fun parseModels(raw: String): List<String> = OpenAiProviderAdapter.parseModels(raw)
}

object MistralProviderAdapter : OpenAiCompatibleProviderAdapter()
object DeepSeekProviderAdapter : OpenAiCompatibleProviderAdapter()
object PerplexityProviderAdapter : OpenAiCompatibleProviderAdapter()
object HuggingFaceProviderAdapter : OpenAiCompatibleProviderAdapter()
object ApinexProviderAdapter : OpenAiCompatibleProviderAdapter()
