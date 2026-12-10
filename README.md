# AI Super Hub

Unified mobile-first multilingual AI application (Android Kotlin + Jetpack Compose) paired with a separate, secure Node.js + TypeScript + Express backend foundation.

## Project Structure

- `/` (`app/`, `build.gradle.kts`, `settings.gradle.kts`) — Android Kotlin + Jetpack Compose application (preserved at repository root for Gradle & Android build compatibility).
- `/backend/` — Separate Node.js + TypeScript + Express API backend designed for Google Cloud Run.

## Security Model

- All external AI provider API keys (`GEMINI_API_KEY`, `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `DEEPSEEK_API_KEY`) live exclusively on the backend server.
- The Android APK never stores private AI provider keys and sends the active user's Firebase ID token (`Authorization: Bearer <FIREBASE_ID_TOKEN>`) to the HTTPS backend, which independently verifies tokens before serving AI requests.
- Cloud Firestore user profiles (`/users/{userId}`) are protected by zero-trust security rules (`firestore.rules`) restricting read/write/delete strictly to `request.auth.uid == userId` and blocking privilege escalation.
- See `/backend/README.md` for local development and manual Cloud Run deployment steps.

## Firebase Setup & Configuration

Firebase Authentication (Google Sign-In via Jetpack Credential Manager) and Cloud Firestore (`ai-studio-android-aisuperh-3f197cc0-502a-4a03-928e-0fa0d1e46eef`) are wired via `app/google-services.json`, `app/src/main/res/values/firebase_applet_config.xml`, and `firestore.rules`.

1. **Firebase Project**: Ensure your Firebase project (`gen-lang-client-0844213910`) is active in the [Firebase Console](https://console.firebase.google.com/).
2. **Android App Registration**: Verify the Android app package name is `com.aistudio.aisuperhub.qmtxzv` with your debug/release SHA-1 and SHA-256 signing fingerprints registered under **Project Settings → Your Apps**.
3. **Google Sign-In Provider**: Confirm **Authentication → Sign-in method → Google** is enabled and `app/google-services.json` includes the Web client (`client_type: 3`) for `R.string.default_web_client_id`.
4. **Optional Email/Password Provider**: To enable Email/Password login, registration, and password reset in addition to Google Sign-In, open **Authentication → Sign-in method → Email/Password** in the Firebase Console and toggle **Enable**.
5. **Cloud Firestore & Rules**: Confirm the named database in `app/src/main/res/values/firebase_applet_config.xml` exists and deploy `firestore.rules`.
6. **Backend Token Verification**: Set `FIREBASE_PROJECT_ID=gen-lang-client-0844213910` in your backend server environment (`/backend/.env` or Cloud Run environment variables). The backend verifies incoming Firebase ID tokens against Google's Firebase JWKS public keys without trusting any client-supplied user ID.
