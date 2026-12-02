# Raphael 2.0 — API architecture

## Dedicated providers

The registry contains ten independent providers. There is no Universal API provider, generic key slot, universal priority or universal settings page. Each provider has its own official key destination, documentation URL, endpoint, model catalogue endpoint (when documented), protocol, authentication and request/response handling.

| Provider | Protocol / endpoint | Key page |
|---|---|---|
| Gemini | Gemini `generateContent` | https://aistudio.google.com/app/apikey |
| OpenAI | OpenAI Chat Completions | https://platform.openai.com/api-keys |
| OpenRouter | OpenAI-compatible chat | https://openrouter.ai/settings/keys |
| Groq | OpenAI-compatible chat | https://console.groq.com/keys |
| Anthropic Claude | Anthropic Messages | https://console.anthropic.com/settings/keys |
| Mistral AI | OpenAI-compatible chat | https://console.mistral.ai/api-keys/ |
| DeepSeek | OpenAI-compatible chat | https://platform.deepseek.com/api_keys |
| Perplexity | Chat Completions | https://www.perplexity.ai/settings/api |
| Hugging Face | Inference Providers chat router | https://huggingface.co/settings/tokens |
| Apinex API | Documented OpenAI-compatible Chat Completions | https://apinex.bond/keys |

## Apinex verification

Official developer documentation: https://apinex.bond/developers/models/chat
- Base URL: `https://api.apinex.bond/v1`
- Chat endpoint: `POST https://api.apinex.bond/v1/chat/completions`
- Authentication: `Authorization: Bearer <APINEX_API_KEY>`
- Request: documented OpenAI-compatible JSON with `model` and `messages`
- Response: `choices[].message.content`; usage may be present
- Model discovery: `GET https://api.apinex.bond/v1/models`; use returned IDs only
- Key page: `https://apinex.bond/keys`, an official route on the APinex website. The page's authenticated contents are not publicly inspectable.
- No undocumented Apinex endpoints are called.

## Secret storage and named key slots

`SecureKeyStore` encrypts provider keys with AES-GCM. The AES key is generated and retained by Android Keystore; encrypted blobs are stored in private app preferences. Active key-slot names are stored separately from key material. The API Center supports creating/saving, selecting, renaming and deleting multiple named keys per provider. Older single-key records remain readable as a migration fallback. Never log, print, or commit keys.

## Routing and diagnostics

Default order: Gemini, OpenAI, OpenRouter, Groq, Anthropic, Mistral, DeepSeek, Perplexity, Hugging Face, Apinex. Automatic routing follows the saved priority order, skips disabled providers and providers without an active saved key, and reports the provider actually used. Provider-only mode sends only to the selected provider and never silently falls back. Requests use bounded timeouts and disable automatic POST retries to avoid duplicate billable requests. HTTP 401/403, 429, 5xx, other HTTP failures and network/timeout failures are distinguished. Successful requests record latency and last-success metadata.

Model-catalogue validation uses each provider's configured documented catalogue endpoint. Perplexity has no model-list endpoint configured; its key is verified through Test connection, which sends a real generation request and may consume quota or credits.

## Known limitations / truthful completion checklist

- Streaming transport and incremental streaming UI are not implemented. Chat requests are non-streaming; the UI labels this limitation.
- Live key validation requires real provider credentials and network/account quota; CI does not contain user keys.
- Hugging Face model availability depends on the account, selected inference provider and model permissions.
- Provider identity marks are text initials rather than official brand artwork.
- Automated JUnit tests cover provider routing policy and provider-specific adapter request/response parsing using documented sample payloads. Full HTTP mock-server coverage and live credential-backed checks remain outstanding.
