# Raphael 2.0

Native Android AI assistant built with Kotlin, Jetpack Compose and OkHttp.

## API Control Center

Ten independent provider cards are implemented: Google Gemini, OpenAI, OpenRouter, Groq, Anthropic Claude, Mistral AI, DeepSeek, Perplexity, Hugging Face and Apinex API. There is no Universal API provider, generic key slot, universal priority or universal settings page.

Each card provides an independent enable switch, encrypted key slots (create/save, select, rename and delete), masked key entry, model ID selection, model-catalogue validation where a documented catalogue endpoint exists, a real connection test, last-success/latency/error diagnostics, provider priority controls, official documentation and a dedicated Get API Key link.

- API keys are encrypted with AES-GCM using Android Keystore-backed key material. Only ciphertext is stored in private app preferences; backup is disabled.
- Legacy single-key entries from earlier builds remain readable until replaced or deleted.
- Automatic routing follows the configured priority and skips disabled providers or providers without an active saved key.
- Provider-only mode never falls back.
- HTTP timeouts are bounded; automatic POST retries are disabled to avoid accidental duplicate billable requests.
- Connection tests send one real generation request and may consume quota or credits.
- Perplexity does not expose a documented model-list endpoint in this implementation; use Test connection to verify a key.

## Apinex API

Official documentation: https://apinex.bond/developers/models/chat
- API base URL: `https://api.apinex.bond/v1`
- Chat endpoint: `POST https://api.apinex.bond/v1/chat/completions`
- Authentication: `Authorization: Bearer <API_KEY>`
- Request: OpenAI-compatible `model` and `messages` body
- Response: `choices[].message.content`
- Model discovery: `GET https://api.apinex.bond/v1/models`; the app uses returned model IDs and does not invent a default ID
- Key destination: https://apinex.bond/keys (official APinex site route)

No undocumented Apinex endpoints are used. The key page is an official site route, but its authenticated contents are not publicly inspectable.

## Build

Open `android/` in Android Studio or run `gradle -p android :app:assembleDebug`. The GitHub Actions workflow builds a debug APK with JDK 17, Android SDK 35 and Gradle 8.11.1, then uploads it as a 14-day artifact. Release signing must be configured through CI secrets; no signing secrets belong in source control.

## Verified implementation status

- Ten dedicated provider definitions and provider-specific protocol/auth/request/response adapters are present.
- Encrypted named-key storage, active-key selection, rename/delete, and legacy-key migration support are implemented.
- Automatic routing uses saved priority; provider-only mode does not fall back.
- Model-list validation is available for providers with documented model catalogue endpoints. Perplexity uses a real generation test instead.
- Provider routing policy and provider-specific request/response parsing have automated JUnit tests.
- Streaming transport and incremental chat UI are not implemented yet.
- Live credential-backed tests are not part of CI. Validate each provider from the installed app with your own key; no credentials are included in the repository.
- Provider identity marks are text initials, not official brand artwork.

See [API architecture](docs/API_ARCHITECTURE.md) and [API feature checklist](docs/API_FEATURE_CHECKLIST.md).
