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

Firebase Authentication (Google Sign-In via Jetpack Credential Manager and optional Email/Password) and Cloud Firestore (`(default)` database on `ai-super-hub-4e66d`) are wired via `app/google-services.json`, `app/src/main/res/values/firebase_applet_config.xml`, and `firestore.rules`.

1. **Firebase Project**: Ensure your Firebase project (`ai-super-hub-4e66d`) is active in the [Firebase Console](https://console.firebase.google.com/).
2. **Android App Registration**: Verify the Android app package name is `com.aistudio.aisuperhub.qmtxzv` with your debug/release SHA-1 and SHA-256 signing fingerprints registered under **Project Settings → Your Apps**.
3. **Google Sign-In Provider**: Confirm **Authentication → Sign-in method → Google** is enabled and `app/google-services.json` includes both Android (`client_type: 1`) and Web (`client_type: 3`) OAuth clients.
4. **Optional Email/Password Provider**: To enable Email/Password login, registration, and password reset in addition to Google Sign-In, open **Authentication → Sign-in method → Email/Password** in the Firebase Console and toggle **Enable**.
5. **Cloud Firestore & Rules**: Confirm the `(default)` Firestore database in `ai-super-hub-4e66d` exists and deploy `firestore.rules`.
6. **Backend Token Verification**: Set `FIREBASE_PROJECT_ID=ai-super-hub-4e66d` and `FIRESTORE_DATABASE_ID=(default)` in your backend server environment (`/backend/.env` or Cloud Run environment variables). The backend verifies incoming Firebase ID tokens against Google's Firebase JWKS public keys without trusting any client-supplied user ID.
