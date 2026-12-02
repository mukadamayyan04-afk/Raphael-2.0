package com.raphael.ai.data

enum class Provider(
    val title: String,
    val keyPage: String,
    val modelsUrl: String,
    val defaultModel: String,
    val kind: Kind = Kind.OPENAI
) {
    GEMINI("Google Gemini", "https://aistudio.google.com/app/apikey", "https://generativelanguage.googleapis.com/v1beta/models", "gemini-2.5-flash", Kind.GEMINI),
    OPENAI("OpenAI", "https://platform.openai.com/api-keys", "https://api.openai.com/v1/models", "gpt-4.1-mini"),
    OPENROUTER("OpenRouter", "https://openrouter.ai/settings/keys", "https://openrouter.ai/api/v1/models", "openai/gpt-4.1-mini"),
    GROQ("Groq", "https://console.groq.com/keys", "https://api.groq.com/openai/v1/models", "llama-3.3-70b-versatile"),
    ANTHROPIC("Anthropic Claude", "https://console.anthropic.com/settings/keys", "https://api.anthropic.com/v1/models", "claude-3-5-haiku-latest", Kind.ANTHROPIC),
    MISTRAL("Mistral", "https://console.mistral.ai/api-keys/", "https://api.mistral.ai/v1/models", "mistral-small-latest"),
    DEEPSEEK("DeepSeek", "https://platform.deepseek.com/api_keys", "https://api.deepseek.com/v1/models", "deepseek-chat"),
    PERPLEXITY("Perplexity", "https://www.perplexity.ai/settings/api", "https://api.perplexity.ai/chat/completions", "sonar"),
    HUGGINGFACE("Hugging Face", "https://huggingface.co/settings/tokens", "https://router.huggingface.co/v1/models", "meta-llama/Llama-3.3-70B-Instruct"),
    APINEX("Apinex", "https://apinex.bond/keys", "https://api.apinex.bond/v1/models", "", Kind.APINEX);
    enum class Kind { OPENAI, GEMINI, ANTHROPIC, APINEX }
}
data class ProviderConfig(val enabled: Boolean = false, val model: String, val hasKey: Boolean = false, val status: String = "Not configured")
