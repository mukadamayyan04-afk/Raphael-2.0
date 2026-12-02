package com.raphael.ai.data

import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderAdapterContractTest {
    private val openAiResponse = """{"choices":[{"message":{"role":"assistant","content":"adapter-ok"}}]}"""
    private val modelsResponse = """{"data":[{"id":"model-a"},{"id":"model-b"}]}"""

    @Test fun everyOpenAiCompatibleProviderUsesItsOwnAdapterAndParsesTheDocumentedShape() {
        val providers = listOf(
            Provider.OPENAI, Provider.OPENROUTER, Provider.GROQ, Provider.MISTRAL,
            Provider.DEEPSEEK, Provider.PERPLEXITY, Provider.HUGGINGFACE, Provider.APINEX
        )
        providers.forEach { provider ->
            assertEquals("adapter-ok", provider.adapter.parseChatResponse(openAiResponse))
            assertEquals(listOf("model-a", "model-b"), provider.adapter.parseModels(modelsResponse))
            assertEquals("model-a", provider.adapter.buildChatPayload("model-a", "hello").getString("model"))
        }
        assertEquals(providers.size, providers.map { it.adapter }.toSet().size)
    }

    @Test fun geminiAdapterParsesOnlyGenerateContentModelsAndCandidateParts() {
        val response = """{"candidates":[{"content":{"parts":[{"text":"hello"},{"text":"world"}]}}]}"""
        val models = """{"models":[{"name":"models/gemini-text","supportedGenerationMethods":["generateContent"]},{"name":"models/gemini-embed","supportedGenerationMethods":["embedContent"]}]}"""
        assertEquals("hello\nworld", GeminiProviderAdapter.parseChatResponse(response))
        assertEquals(listOf("gemini-text"), GeminiProviderAdapter.parseModels(models))
        assertTrue(GeminiProviderAdapter.chatUrl(Provider.GEMINI, "gemini-text").endsWith("/gemini-text:generateContent"))
    }

    @Test fun anthropicAdapterUsesMessagesAuthAndTextBlocks() {
        val response = """{"content":[{"type":"text","text":"claude-ok"},{"type":"tool_use","id":"tool-1"}]}"""
        val request = Request.Builder().url("https://example.test").also {
            AnthropicProviderAdapter.applyAuth(it, "secret-test")
        }.build()
        assertEquals("secret-test", request.header("x-api-key"))
        assertEquals("2023-06-01", request.header("anthropic-version"))
        assertEquals("claude-ok", AnthropicProviderAdapter.parseChatResponse(response))
    }

    @Test fun geminiAdapterUsesItsDedicatedApiKeyHeader() {
        val request = Request.Builder().url("https://example.test").also {
            GeminiProviderAdapter.applyAuth(it, "gemini-test")
        }.build()
        assertEquals("gemini-test", request.header("x-goog-api-key"))
        assertEquals(null, request.header("Authorization"))
    }
}
