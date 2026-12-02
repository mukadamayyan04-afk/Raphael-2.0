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

## Current implementation status
- Encrypted named-key storage primitives and persisted provider diagnostics are implemented.
- The visible UI still uses one active/default key per provider; named-key selection and management controls are not yet wired.
- Chat currently uses non-streaming responses.
- Provider order uses accessible up/down controls, not drag-and-drop.
- Real credential-backed validation is not performed by CI. Validate each provider from the app using your own key.
- Provider identity chips are initials, not official brand artwork.

See [API architecture](docs/API_ARCHITECTURE.md) and [API feature checklist](docs/API_FEATURE_CHECKLIST.md).
