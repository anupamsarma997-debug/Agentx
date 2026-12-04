# MyThikana Agent Orchestrator

A Vercel Node.js serverless backend for the Android MyThikana Agent app.

## What it does

- Verifies Firebase ID tokens and restricts access to `AGENT_ALLOWED_EMAIL`.
- Runs ten distinct Gemini specialist calls: Trend Scout, Research Agent, Fact Checker, Meme Creator, Reel Director, Brand Guardian, Audience Analyst, Quality Checker, Publisher Agent and Growth Analyst.
- Uses Gemini Google Search grounding for trend discovery, research and fact-checking; returns source URLs where grounding metadata is available.
- Does not invent audience metrics. Audience and growth agents report `NO_DATA` when no real metrics are supplied.
- Never publishes or schedules a public post. Publisher Agent creates a waiting-for-approval plan; the Android app's existing Meta integration is used only after a person approves a draft.

## Android Firebase Google Sign-In setup

The Android app must include its Firebase configuration to authenticate the founder before the private ten-agent workflow can run.

1. In Firebase Console, open the Firebase project used by the Social Agent and register an Android app with package name `com.aistudio.socialagent.vrtxqa` (or use the exact package already registered for this app).
2. Enable Google as a sign-in provider in Firebase Authentication.
3. Download that Android app's `google-services.json`.
4. In the GitHub repository, open Settings → Secrets and variables → Actions → New repository secret.
5. Easiest on mobile: name the secret `GOOGLE_SERVICES_JSON` and paste the complete JSON file contents as its value. Alternatively, use `GOOGLE_SERVICES_JSON_BASE64` with the Base64-encoded file. Do not paste the JSON or API keys into chat.
6. Add the SHA-1/SHA-256 fingerprints for the APK signing certificate to the Android app settings in Firebase. The release workflow restores the configured debug keystore when one is present in the repository; use the matching signing certificate fingerprints.

The APK workflow restores this secret to `app/google-services.json` during the build. If the secret is missing, the APK can still compile, but Google/Firebase sign-in and the authenticated ten-agent cloud run will not work. The app must show this as unavailable, not as a successful agent run.

## Vercel setup

Set these server-side environment variables (never put them in the Android APK):

- `GEMINI_API_KEY`: optional server-side Google AI Studio API key. If omitted, the Android app sends its configured Gemini key to this private backend over HTTPS for the duration of a request; the backend does not persist or log it.
- `AGENT_ALLOWED_EMAIL`: the one verified Google account allowed to use this private agent workspace.
- `FIREBASE_PROJECT_ID`: optional; defaults to `yourthikana-e53a5`. Firebase ID tokens from any other project are rejected.

Deploy this directory as the Vercel project root. Node.js 20+ is required.

Endpoints:

- `GET /api/health`: readiness information (never returns secrets).
- `POST /api/agents/run`: requires `Authorization: Bearer <Firebase ID token>`.

The Firebase ID token's signature is checked against Google's published Secure Token certificates. Its audience/issuer must match `FIREBASE_PROJECT_ID`, and its verified email must match `AGENT_ALLOWED_EMAIL`.

## Request

```json
{
  "language": "HINGLISH",
  "locationFocus": "India, Northeast priority",
  "previousCampaigns": [],
  "performanceMetrics": { "status": "NO_DATA" },
  "socialAccountStatus": "CONNECTED"
}
```

The response contains the ten agent states, source references, three meme drafts, one Reel script, quality status and a publisher approval gate.

## Persistence and daily runs

The endpoint is stateless by design. The Android app persists returned drafts in its Room database and supplies a short campaign history on the next run. The app-supplied Gemini key is passed only in an HTTPS request header and is not written to server storage or logs. The app-open daily guard controls one run per India-local day. This avoids adding a paid database or exposing Meta tokens to the backend. A cloud-only cron that can keep working when the phone is off is intentionally not claimed by this first release.

## Cost and safety

Ten specialist calls use Gemini API quota and may incur charges if the account's free quota is exceeded. Google Search grounding availability and quota depend on the Gemini project. Do not enable unattended publishing. Review all source-backed claims and every draft before publishing.
