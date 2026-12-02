# API feature checklist

- [x] Ten dedicated provider registry entries
- [x] No Universal API provider or universal key slot
- [x] Provider-specific key creation destinations
- [x] Android Keystore AES-GCM encrypted key storage
- [x] Provider-specific auth headers and request/response handling
- [x] Apinex official base URL, Bearer auth, chat schema and models endpoint documented
- [x] Bounded network timeouts and categorized HTTP failures
- [x] Provider-specific connection validation where a model catalogue endpoint exists
- [ ] Live validation against real credentials for all ten providers
- [ ] Streaming transport and streaming UI
- [ ] Multiple named API-key slots per provider
- [ ] User-driven drag-and-drop priority ordering
- [ ] Automated adapter contract tests with mocked provider responses
- [ ] Persisted per-provider latency, last-success and last-error diagnostics
