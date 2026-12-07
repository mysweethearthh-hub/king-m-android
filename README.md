# KING M AI Assistant — Android App

KING M ka mobile app — chat + voice, Jarvis HUD look (web app jaisa).

- **Package:** `com.murad.kingm` · **minSdk 24** · Kotlin
- **AI:** Groq API, model `gpt-oss-120b` (https://api.groq.com/openai/v1/chat/completions)
- **Voice input:** Android SpeechRecognizer (muft, ur-PK)
- **Voice output:** Android TextToSpeech (muft, ur-PK → English fallback)
- **UI:** dark Jarvis HUD — bg `#05080f`, cyan `#35d3ff` + gold `#f5c542`, bara gol MIC button, Roman Urdu labels
- **Launcher icon:** murad ki photo se bana 3D cartoon avatar (mascot nahi)

## v1 me kya hai

- Chat — Roman Urdu / Hindi / English, seedhe mukhtasar jawab
- Bolo (MIC) + jawab bol kar sunao (toggle)
- Offline commands (bina key ke): YouTube kholo, alarm/timer lagao, time/date batao
- Settings me Groq API key (sirf phone par save hoti hai, code me kabhi nahi)

## Install karne ka tareeqa

1. **APK lo:** GitHub → is repo ke **Actions** tab → sab se upar wali green run → **Artifacts** → `app-debug` download karo (zip ke andar `app-debug.apk` hai).
2. **Phone par install karo:** APK kholo → "Unknown sources / Install unknown apps" ki ijazat do → Install.
3. **Groq key dalo (muft):**
   - https://console.groq.com/keys par jao → **Create API Key** → key copy karo (`gsk_…`).
   - App kholo → **Settings** → key paste karo → **Save karo**.
   - Bina key ke bhi app chalegi — lekin AI jawab ke liye key lazmi hai (YouTube/alarm/time bina key ke chalte hain).
4. **Mic ijazat:** pehli dafa MIC dabane par mic ki permission do.

## Build (GitHub Actions — automatic)

Har `main` push par build chalta hai: debug APK + release APK + AAB.
Workflow: `.github/workflows/android.yml` (AGP 8.13.2, Gradle 8.13, Kotlin 1.9.22, JDK 17).
Release APK **debug keystore se sign** hota hai — Play Store ke liye nahi, sirf test/install ke liye.

## Notes

- Koi secret/key/password repo me nahi hai — na code me, na gradle me, na workflow me.
- Koi paid service nahi, koi accessibility permission nahi.
- Icon: `tools/make-icon.py` se dobara banao (source: `icon-source/murad-avatar.webp`).
