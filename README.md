# Raphael 2.0

Native Android AI assistant and provider control center. The Android application lives in android/ and is built with Kotlin, Jetpack Compose and OkHttp.

## Features in this build
- Ten dedicated provider configurations: Gemini, OpenAI, OpenRouter, Groq, Anthropic, Mistral, DeepSeek, Perplexity, Hugging Face and Apinex.
- Independent enable/disable, model ID, key save/delete, visibility toggle, provider-specific Get API Key link and connection test.
- API keys encrypted with AES-GCM; encryption key is generated and held by Android Keystore. Android backup is disabled.
- Provider-aware chat adapters for Gemini, Anthropic and OpenAI-compatible APIs, with ordered fallback across enabled providers.
- GitHub Actions workflow builds a debug APK and uploads it as an artifact.

## Build
Open android/ in Android Studio, or run gradle -p android :app:assembleDebug. CI uses JDK 17, Android SDK and Gradle 8.11.1.

## Security notes
Keys are not committed to the repository and are not written to logs. A key is only transmitted to the provider endpoint configured in the corresponding adapter. Use a restricted/test key where available and revoke keys you no longer need. The app currently uses non-streaming chat requests; streaming, live model-catalog selection, and deeper provider-specific error normalization remain future work.
