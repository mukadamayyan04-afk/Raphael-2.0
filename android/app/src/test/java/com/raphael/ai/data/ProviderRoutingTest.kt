package com.raphael.ai.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderRoutingTest {
    @Test fun automaticModeUsesConfiguredPriorityAndSkipsDisabledProviders() {
        val configs = Provider.entries.associateWith { provider ->
            ProviderConfig(enabled = provider != Provider.GROQ, model = provider.defaultModel, priority = provider.ordinal)
        }.toMutableMap()
        configs[Provider.OPENAI] = configs.getValue(Provider.OPENAI).copy(priority = 0)
        configs[Provider.GEMINI] = configs.getValue(Provider.GEMINI).copy(priority = 1)

        assertEquals(
            listOf(Provider.OPENAI, Provider.GEMINI, Provider.OPENROUTER, Provider.ANTHROPIC, Provider.MISTRAL, Provider.DEEPSEEK, Provider.PERPLEXITY, Provider.HUGGINGFACE, Provider.APINEX),
            providerCandidates(configs, Provider.GEMINI, onlySelected = false)
        )
    }

    @Test fun providerOnlyModeNeverFallsBack() {
        val configs = mapOf(
            Provider.GEMINI to ProviderConfig(enabled = true, model = Provider.GEMINI.defaultModel),
            Provider.OPENAI to ProviderConfig(enabled = true, model = Provider.OPENAI.defaultModel)
        )
        assertEquals(listOf(Provider.OPENAI), providerCandidates(configs, Provider.OPENAI, onlySelected = true))
        assertEquals(emptyList<Provider>(), providerCandidates(configs, Provider.APINEX, onlySelected = true))
    }
}
