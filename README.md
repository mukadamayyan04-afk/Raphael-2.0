# Raphael 2.0

Native Android AI assistant built with Kotlin, Jetpack Compose and OkHttp.

## API Control Center
- Ten separately configured providers: Gemini, OpenAI, OpenRouter, Groq, Anthropic Claude, Mistral, DeepSeek, Perplexity, Hugging Face and Apinex.
- No Universal API provider or generic key slot.
- Provider-specific authentication, request body, endpoint and response parsing.
- API keys encrypted with AES-GCM using Android Keystore-backed key material.
- Per-provider enable/disable, key save/delete, masked input, model ID, connection validation and Get API Key link.
- Ordered fallback; missing/disabled providers are skipped; selected-provider-only mode is supported by the chat routing controls.
- Bounded HTTP timeouts and categorized authentication, quota/rate-limit and server errors.

## Apinex
Official docs: https://apinex.bond/developers/models/chat
- Base URL: https://api.apinex.bond/v1
- Chat endpoint: POST /v1/chat/completions
- Authentication: Bearer API key
- Model IDs: GET /v1/models catalogue; no guessed model IDs.
- Key creation: https://apinex.bond/keys

## Build
Open android/ in Android Studio or run `gradle -p android :app:assembleDebug`. CI uses JDK 17, Android SDK and Gradle 8.11.1.

## Status
This is an incremental implementation, not a claim that every provider has been live-tested. Streaming, named multiple-key slots per provider, full drag-reorder UI and real account-backed validation remain follow-up work. See [API architecture](docs/API_ARCHITECTURE.md).
