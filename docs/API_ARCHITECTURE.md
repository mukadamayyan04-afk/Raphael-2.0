# Raphael 2.0 API architecture

## Provider registry
Provider.kt is the single registry for the ten dedicated providers, key-creation pages, model catalogue endpoints, default model suggestions and protocol family. Apinex uses its documented API root https://api.apinex.bond/v1 and dashboard https://apinex.bond/keys. Its model ID is intentionally blank until the account's available models are checked.

## Secret storage
SecureKeyStore encrypts each key with AES/GCM/NoPadding. The AES key is generated in Android Keystore and never exported. Ciphertext is stored in private app preferences; plaintext is held only while the user edits or a request is made. Android backup is disabled.

## Routing
The chat screen tries the selected provider first if enabled, then other enabled providers in the fixed order: Gemini, OpenAI, OpenRouter, Groq, Anthropic, Mistral, DeepSeek, Perplexity, Hugging Face, Apinex. Missing keys are skipped. The visible status identifies the provider that returned the answer or the last failure.

## Known limitations
This first native implementation uses non-streaming requests. Model IDs are editable; provider catalogue tests are basic reachability checks and do not yet expose a searchable model picker. Provider-specific quotas, usage costs, streaming and richer retry/backoff remain to be implemented and verified against live accounts.
