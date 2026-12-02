package com.raphael.ai.data

enum class Provider(
    val title: String,
    val keyPage: String,
    val docsPage: String,
    val chatUrl: String,
    val modelsUrl: String?,
    val defaultModel: String,
    val adapter: ProviderAdapter
) {
    GEMINI("Google Gemini", "https://aistudio.google.com/app/apikey", "https://ai.google.dev/api/generate-content", "https://generativelanguage.googleapis.com/v1beta/models", "https://generativelanguage.googleapis.com/v1beta/models", "", GeminiProviderAdapter),
    OPENAI("OpenAI", "https://platform.openai.com/api-keys", "https://platform.openai.com/docs/api-reference/chat", "https://api.openai.com/v1/chat/completions", "https://api.openai.com/v1/models", "", OpenAiProviderAdapter),
    OPENROUTER("OpenRouter", "https://openrouter.ai/settings/keys", "https://openrouter.ai/docs/api-reference/overview", "https://openrouter.ai/api/v1/chat/completions", "https://openrouter.ai/api/v1/models", "", OpenRouterProviderAdapter),
    GROQ("Groq", "https://console.groq.com/keys", "https://console.groq.com/docs/api-reference", "https://api.groq.com/openai/v1/chat/completions", "https://api.groq.com/openai/v1/models", "", GroqProviderAdapter),
    ANTHROPIC("Anthropic Claude", "https://console.anthropic.com/settings/keys", "https://docs.anthropic.com/en/api/messages", "https://api.anthropic.com/v1/messages", "https://api.anthropic.com/v1/models", "", AnthropicProviderAdapter),
    MISTRAL("Mistral AI", "https://console.mistral.ai/api-keys/", "https://docs.mistral.ai/api/", "https://api.mistral.ai/v1/chat/completions", "https://api.mistral.ai/v1/models", "", MistralProviderAdapter),
    DEEPSEEK("DeepSeek", "https://platform.deepseek.com/api_keys", "https://api-docs.deepseek.com/", "https://api.deepseek.com/chat/completions", "https://api.deepseek.com/models", "", DeepSeekProviderAdapter),
    PERPLEXITY("Perplexity", "https://www.perplexity.ai/settings/api", "https://docs.perplexity.ai/", "https://api.perplexity.ai/chat/completions", null, "sonar", PerplexityProviderAdapter),
    HUGGINGFACE("Hugging Face", "https://huggingface.co/settings/tokens", "https://huggingface.co/docs/inference-providers", "https://router.huggingface.co/v1/chat/completions", "https://router.huggingface.co/v1/models", "", HuggingFaceProviderAdapter),
    APINEX("Apinex API", "https://apinex.bond/keys", "https://apinex.bond/developers/models/chat", "https://api.apinex.bond/v1/chat/completions", "https://api.apinex.bond/v1/models", "", ApinexProviderAdapter)
}

data class ProviderConfig(
    val enabled: Boolean = false,
    val model: String,
    val hasKey: Boolean = false,
    val status: String = "Not configured",
    val priority: Int = 0,
    val lastLatencyMs: Long? = null,
    val lastSuccess: String = "Never",
    val lastError: String = ""
)
