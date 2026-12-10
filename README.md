# هواشناسی تهران (تستی) — Tehran Weather (test)

Small Android test app (Kotlin, Jetpack Compose, Material 3, single activity, MVVM, minSdk 24, v0.1.0).
Tehran only. No ads, no server, no signup, no API keys.

- **Source 1:** irimo.ir station page 1639 (HTML, parsed with regex; Persian digits converted). irimo.ir answers
  only Iranian IPs, so outside Iran it times out and the app falls back automatically.
- **Source 2:** Open-Meteo (fallback for current weather, and always for the 7-day forecast).
- Test-status section per source (✅ time in ms / ❌ message + HTTP code), refresh button, cached last good data
  shown offline with «آخرین به‌روزرسانی: ساعت X».

Build: `./gradlew test lint assembleDebug`. CI (GitHub Actions) runs on every push to `main` and uploads the debug APK.
