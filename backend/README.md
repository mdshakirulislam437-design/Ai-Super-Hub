# AI Super Hub — Secure Backend Server

Node.js + TypeScript + Express backend foundation for **AI Super Hub**, designed for Google Cloud Run deployment. All external AI provider API keys stay strictly on the server.

## Architecture

- `GET /health` — Server liveness probe (no secrets exposed).
- `GET /api/v1/providers` — Lists configured vs unconfigured AI providers and supported models.
- `POST /api/v1/chat` — Authenticated, rate-limited, validated AI chat router supporting Gemini, OpenAI, Claude, and DeepSeek.
- `POST /api/v1/conversations`, `GET /api/v1/conversations`, `GET /api/v1/conversations/search`, `GET/PATCH/DELETE /api/v1/conversations/:conversationId`, `POST/GET /api/v1/conversations/:conversationId/messages` — Authenticated, owner-scoped conversation history management, search, pagination, and duplicate-safe message persistence.

## Local Development

```bash
cd backend
cp .env.example .env
npm install
npm test
npm run build
```

To run locally in development mode:
```bash
NODE_ENV=development ALLOW_DEV_AUTH_BYPASS=true npm run dev
```

Android Emulator connects to local development server at:
- `http://10.0.2.2:8080/`

> Never use `ALLOW_DEV_AUTH_BYPASS=true` in production; `loadEnvironment()` rejects it if `NODE_ENV=production`.

## Google Cloud Run Deployment (Manual)

1. Build & push container image to Artifact Registry, or deploy from source:
   ```bash
   gcloud run deploy ai-super-hub-backend \
     --source ./backend \
     --region us-central1 \
     --no-allow-unauthenticated
   ```
   *(If public mobile access is required with Firebase Auth JWT enforcement at the Express layer, pass `--allow-unauthenticated` and configure `FIREBASE_PROJECT_ID` + `ALLOWED_ORIGINS`.)*
2. Configure server-side secrets (Cloud Run Secret Manager / env vars):
   - `NODE_ENV=production`
   - `FIREBASE_PROJECT_ID=<your-firebase-project-id>`
   - `ALLOWED_ORIGINS=<https://your-allowed-origins>`
   - At least one AI provider key (`GEMINI_API_KEY`, `OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `DEEPSEEK_API_KEY`).
3. Configure the resulting HTTPS Cloud Run URL in Android `BACKEND_BASE_URL`.
