# Bondhu AI — Android Companion

**Tagline:** Your Smart Personal AI Companion  
**Application ID:** `com.yourbrand.bondhuai`  
**Languages:** Bengali (`bn`, default) & English (`en`)  
**Platform:** Native Android (Kotlin + Jetpack Compose + Material 3)

## Implemented Features
1. **Splash Screen** — Animated brand mark, wordmark, tagline, and preference loading transition.
2. **Onboarding** — 3 illustrated slides (`Chat`, `Voice & Image`, `Documents & Writing`) with language toggle, Skip, Next, and Get Started saved in DataStore.
3. **Authentication** — Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`) with Firebase Auth + optional Guest Mode (on-device Room history only).
4. **Home Dashboard** — Personalized header, animated glowing AI orb, `"কীভাবে সাহায্য করতে পারি?"`, multiline prompt bar (Send, Mic, Image, PDF), 6 quick action cards, and real recent conversations.
5. **Real AI Chat** — Firebase AI Logic (`gemini-4-hydrogen` primary with `ThinkingLevel.LOW` and automatic failover to `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL`), streaming replies, multi-turn active conversation context, Bengali/English auto-matching, Markdown & JetBrains Mono code blocks, Copy, Share, Regenerate, Stop, Clear, Retry, TTS read-aloud, and AI Safety Report.
6. **Voice Assistant** — Runtime `RECORD_AUDIO` request only on mic tap, Android `SpeechRecognizer` (`bn-BD` / `en-US`) with graceful fallback, editable recognized text before sending, and `TextToSpeech` play/pause/stop controls.
7. **Ask with Image** — Zero-permission Android Photo Picker (`PickVisualMedia`), preview/remove/replace, explicit user consent before sending to Gemini, multimodal streaming output, retry/error states.
8. **PDF Assistant** — SAF document picker (`OpenDocument`), local text extraction (`FlateDecode` + `BT..ET` streams), `PdfRenderer` password-protected & page-count detection, scanned PDF visual fallback, Summarize / Key Points / Study Notes / Explain Terms / Q&A, explicit consent.
9. **AI Writing Studio** — 11 tools: Email Writer, CV & Resume Helper, Application Writer, Social Media Caption, Facebook Post Writer, Blog Writer, Text Rewriter, Grammar Correction, Translation, Content Summarizer, and Creative Ideas.
10. **Chat History** — Cloud Firestore for authenticated users (strictly isolated under `users/{uid}`), Room on-device storage for guests, live search, chronological sort, rename, delete single, delete all.
11. **Profile & Settings** — Profile avatar/info, language toggle, Dark/Light/System themes, voice locale & speech rate, clear history, legal/privacy dialogs, AI safety reporting, Sign Out, and real re-auth-aware Account Deletion.

## Firebase Setup & Security Rules
- **No raw `GEMINI_API_KEY` is used or packaged in the APK.** All Gemini requests go through Firebase AI Logic with Firebase App Check (`DebugAppCheckProviderFactory` in debug, `RecaptchaAppCheckProviderFactory` in release).
- **Firestore Database ID:** Configured via `app/src/main/res/values/firebase_applet_config.xml` (`firestore_database_id`). Never use parameterless `Firebase.firestore`.
- **Security Rules:** `firestore.rules` enforces strict per-user ownership on `/users/{uid}`, `/conversations/{conversationId}`, `/messages/{messageId}`, and `/reports/{reportId}`, verified via `firestore.test.js` (`5/5` tests passing on local Firestore emulator).

## Manual Release Configuration (Required Before Google Play)
1. **Legal & Support URLs** — Fill these empty strings in `app/src/main/res/values/strings.xml`:
   - `privacy_policy_url` (public HTTPS URL)
   - `terms_of_service_url` (public HTTPS URL)
   - `account_deletion_url` (public HTTPS external deletion page required by Play Store Data Safety policy)
   - `support_email`
2. **Release Signing Keystore** — Provide `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` environment variables for signed release AAB/APK builds (`./gradlew :app:bundleRelease`). Register the **release** keystore SHA-1 and SHA-256 in Firebase Console for Google Sign-In.
3. **App Check Production Verification** — Confirm `recaptcha_site_key` in `firebase_applet_config.xml` matches your Play-released package `com.yourbrand.bondhuai` in Google Cloud reCAPTCHA Enterprise.
4. **Google Play Console** — Complete the Data Safety form (Audio is processed on-device/transiently; Images & PDFs are not permanently stored; Chat text is stored in Cloud Firestore only for signed-in users; Account deletion is available in-app and via web URL). Note: Google Play review approval is never guaranteed.

## Local Testing Commands
```bash
# Firestore security rules test suite
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js

# Kotlin compile check
./gradlew :app:compileDebugKotlin

# Unit & Robolectric tests
./gradlew :app:testDebugUnitTest
```
