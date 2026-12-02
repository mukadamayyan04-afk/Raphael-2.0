# Raphael 2.0 — API architecture

## Dedicated providers
The registry contains ten independent providers. There is no Universal API provider, key slot, priority or settings page. Provider-specific endpoint, protocol, authentication, documentation and key-creation URL are defined in Provider.kt.

| Provider | Protocol | Key page |
|---|---|---|
| Gemini | Gemini generateContent | https://aistudio.google.com/app/apikey |
| OpenAI | OpenAI Chat Completions | https://platform.openai.com/api-keys |
| OpenRouter | OpenAI-compatible | https://openrouter.ai/settings/keys |
| Groq | OpenAI-compatible | https://console.groq.com/keys |
| Anthropic | Messages API | https://console.anthropic.com/settings/keys |
| Mistral | OpenAI-compatible chat | https://console.mistral.ai/api-keys/ |
| DeepSeek | OpenAI-compatible chat | https://platform.deepseek.com/api_keys |
| Perplexity | Chat Completions | https://www.perplexity.ai/settings/api |
| Hugging Face | Inference Providers router | https://huggingface.co/settings/tokens |
| Apinex | Documented OpenAI-compatible Chat Completions | https://apinex.bond/keys |

## Apinex verification
Official developer docs: https://apinex.bond/developers/models/chat
- Base URL: https://api.apinex.bond/v1
- Chat: POST https://api.apinex.bond/v1/chat/completions
- Auth: Authorization: Bearer <APINEX_API_KEY>
- Body: model, messages, optional stream/temperature/max_tokens
- Response: choices[].message.content; usage may be present
- Models: GET https://api.apinex.bond/v1/models; use returned IDs only.
- Key page: https://apinex.bond/keys (linked by APinex's official documentation)
No undocumented Apinex endpoints are used.

## Secret storage
SecureKeyStore encrypts provider keys with AES-GCM. The AES key is generated and held by Android Keystore; encrypted blobs are stored in private app preferences. Never log, print, or commit keys. Current implementation provides one active key per provider; additional named key slots are not yet exposed in the UI.

## Routing and diagnostics
Default order: Gemini, OpenAI, OpenRouter, Groq, Anthropic, Mistral, DeepSeek, Perplexity, Hugging Face, Apinex. Disabled providers and providers without a saved key are skipped. Explicit provider-only mode must not silently fall back. Requests use bounded timeouts. HTTP 401/403, 429, 5xx and other failures are distinguished. The app reports the provider used and latency for successful requests.

## Known limitations / truthful completion checklist
- Model catalog discovery is supported where a documented catalog endpoint is available. Perplexity has no catalog endpoint configured here; its documented default model remains editable.
- Streaming UI/transport is not yet implemented. All chat requests are non-streaming.
- Provider adapters and API contracts compile-checked by CI, but live key validation requires a real provider key and network/account quota.
- Hugging Face model availability is account/provider dependent.
- No live API credentials are included in tests or repository.
