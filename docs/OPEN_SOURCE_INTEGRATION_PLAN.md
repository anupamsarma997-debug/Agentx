# MyThikana Agent — Open-Source Integration Blueprint

## Product objective
Build a reliable, source-grounded, multi-agent social growth system for MyThikana. The Android app remains the user-facing control centre. Long-running research, orchestration, memory, media workflows and publishing belong in a separately deployable backend so they can run when Android is closed.

## Non-negotiable product rules
- No fake trend claims, invented metrics, fabricated sources, simulated publishing success or demo data presented as real.
- Every research item stores source URL, publisher, published/observed time, retrieval time, evidence excerpt/hash and verification state.
- Human approval is required before any public post. No autonomous public publishing until the user explicitly enables it for a platform and content class.
- Respect official platform APIs, rate limits, OAuth scopes, platform policies and account eligibility.
- Store secrets only server-side; never embed API keys, OAuth client secrets or long-lived tokens in the Android APK.
- Keep the existing Android application working; integrations are feature-flagged and fail closed.
- Every dependency and reused codebase must pass licence, security, maintenance and compatibility review before adoption.

## Target architecture

```
Android (Kotlin + Jetpack Compose)
  Dashboard / Agent activity / Draft review / Calendar / Connections / Analytics
             |
             | authenticated HTTPS API
             v
MyThikana Agent Backend (Python service)
  API + auth + job queue + scheduler + audit log
             |
             +-- LangGraph: durable orchestration, retries, checkpoints, approvals
             +-- Research agents: trends, news, audience questions, competitor watch
             +-- Verification agent: source checks, dates, claim/evidence matching
             +-- Brand/quality agent: MyThikana voice, originality, policy checks
             +-- Creative agents: meme, caption, carousel, reel script/storyboard
             +-- Memory: campaign history, brand rules, approved performance insights
             +-- Media adapters: image/video generation workflow providers
             +-- Publishing adapters: official platform APIs / Postiz integration
             +-- Analytics: platform metrics, attribution, learning and reports
             |
             +-- PostgreSQL + object storage + Redis/queue
```

## Open-source candidates and intended use

| Project | Intended role | Integration approach | Licence gate |
|---|---|---|---|
| LangGraph — https://github.com/langchain-ai/langgraph | Main durable agent workflow, state, retries, human approval | Backend library | Verify current repository licence and version before pinning |
| Postiz — https://github.com/gitroomhq/postiz-app | Social calendar, channels, publishing and analytics | Prefer supported API/service boundary; avoid copying UI/backend wholesale | AGPL obligations require legal review before self-hosting/modifying/distributing |
| Mem0 — https://github.com/mem0ai/mem0 | Long-term brand and campaign memory | Backend memory adapter; keep user data export/delete controls | Verify exact edition and licence; hosted features may differ |
| ComfyUI — https://github.com/Comfy-Org/ComfyUI | Composable image/media generation workflows | Separate media worker/API; do not bundle into Android | GPL obligations and model/checkpoint licences must be checked separately |
| CrewAI — https://github.com/crewAIInc/crewAI | Optional specialist-agent experiment | Benchmark against LangGraph; do not run two orchestrators by default | Verify current licence and dependencies |
| LangChain social-media-agent — https://github.com/langchain-ai/social-media-agent | Reference patterns for research and content workflows | Learn from patterns; selectively reimplement compatible components | Inspect repository and each dependency licence |
| Postmill — https://github.com/postmill-ai/postmill-app | Reference for campaign/content UX and automation | Reference only until repository status, licence and API are verified | Do not copy code without verified licence |

Do not assume a repository is permissively licensed because it is public or called open source. Review root LICENSE, package-level licences, model weights, fonts, media assets and transitive dependencies. Keep a Software Bill of Materials (SBOM) and attribution notices.

## Specialist workflow

1. **Planner** creates a daily brief and assigns bounded tasks.
2. **Trend researcher** gathers current signals from permitted feeds/APIs; records timestamps and links.
3. **Evidence verifier** checks source quality, dates, duplicates and unsupported claims.
4. **Audience analyst** maps trends to travellers, hotel owners and local discovery needs.
5. **Brand guardian** ensures content is genuinely about MyThikana, not generic viral bait.
6. **Creative team** generates at least 3 distinct meme concepts, 1 reel storyboard, captions, CTA and platform variants.
7. **Quality gate** checks originality, language, factuality, copyright risk, safety and brand fit.
8. **Human review** presents preview, source cards and approve/edit/reject controls.
9. **Scheduler/publisher** schedules only approved assets and uses official APIs.
10. **Analyst** imports real platform metrics and recommends experiments; never fabricates reach or conversions.

## Daily campaign output
- Three original MyThikana memes (Hindi/Hinglish/Roman Assamese variants).
- One reel concept with hook, scene-by-scene storyboard, voiceover, captions and CTA.
- One optional carousel/owner education post when a verified topic merits it.
- Trend/source digest with freshness and confidence labels.
- Duplicate and near-duplicate check against previous campaigns.
- Drafts remain unpublished until approval.

## Backend API contract (initial)
- `GET /health` — service health, no secrets.
- `POST /v1/campaigns/daily` — idempotently enqueue daily campaign.
- `GET /v1/campaigns/{id}` — state, evidence and outputs.
- `GET /v1/drafts` — pending drafts.
- `POST /v1/drafts/{id}/approve` — explicit approval with audit record.
- `POST /v1/drafts/{id}/reject` — rejection and reason.
- `POST /v1/drafts/{id}/schedule` — schedule approved content.
- `GET /v1/connections` — connection status without exposing tokens.
- `GET /v1/analytics/summary` — real imported metrics with source and period.

All endpoints require authenticated users, rate limits, request validation and audit events. Use idempotency keys for campaign and publish operations.

## Data and security
- PostgreSQL for campaigns, sources, drafts, approvals, jobs, connections metadata and analytics.
- Redis or a durable queue for background work; workers must retry safely.
- Object storage for generated media with private-by-default access and expiring signed URLs.
- Encrypt tokens at rest; isolate tenant/user data; redact secrets from logs.
- Keep platform OAuth refresh tokens server-side. Revoke and rotate on disconnect.
- Add retention, export and deletion controls for memory and user content.
- Add moderation, prompt-injection resistance for fetched webpages, SSRF protection and URL allowlists.
- Back up data and test restore procedures.

## Android execution model
App-open may request an idempotent daily campaign and immediately show progress. Android WorkManager can provide best-effort periodic refresh, but force-stop and OS restrictions mean it cannot guarantee continuous execution. A backend scheduler/worker is required for dependable daily runs while the app is closed.

## Rollout phases and acceptance gates

### Phase A — Reliability foundation
- Fix all current CI failures.
- Keep fake publishing outcomes impossible.
- Add backend API contract, auth, job IDs, status polling and feature flags.
- Add unit/integration tests for idempotency, approval and retry behavior.

### Phase B — Research and verification
- Implement real source adapters (RSS/official sources/approved APIs).
- Persist evidence and timestamps.
- Test stale-source rejection, duplicate detection and unsupported-claim rejection.

### Phase C — Multi-agent creative workflow
- Add planner, researcher, verifier, brand guardian, meme/reel creators and evaluator.
- Add memory with explicit privacy controls.
- Add benchmark set for Hindi, Hinglish and Roman Assamese outputs.

### Phase D — Media generation
- Android Reel Studio uses Jetpack Media3 Transformer for on-device multi-clip sequencing, 9:16 (1080×1920) crop/scale, burned-in caption overlays and MP4 export. This is the free-first editing path and does not require a cloud video API.
- Reel Studio can request an AI-authored Hinglish Reel script and scene plan through the app's configured Gemini text-generation client. The user reviews the script, chooses source clips, and the app composes them locally.
- Optional voice-over is synthesized with the Android device's installed TextToSpeech engine and mixed into the local composition. Availability and voice quality depend on the phone's installed TTS voices.
- The current implementation does not generate new photorealistic video footage from text. A dedicated text-to-video model/provider is not enabled; do not label user-supplied footage as AI-generated.
- AI text-to-video is a separate provider integration. Do not claim it is enabled until a server-side provider adapter, credentials, quota/cost guard, job polling, media storage and end-to-end tests exist.
- Prefer a provider with a genuine free allowance, but treat free credits as limited and changeable. Never embed provider secrets in the APK or silently switch to paid generation.
- Verify model and asset licences, public media URL requirements and storage costs.
- Keep fallback output labelled as fallback.

### Phase E — Publishing and analytics
- Connect one platform at a time using official OAuth/API.
- Test on private/test accounts first.
- Publish only approved drafts; verify the returned remote post ID/URL.
- Import actual metrics and show collection time and source.

### Phase F — Production hardening
- Monitoring, alerting, quotas, cost limits, abuse prevention, backups, SBOM and security review.
- Load tests, recovery tests and end-to-end Android/backend tests.

## Definition of done
A feature is complete only when its real integration works, tests pass, failure states are visible, licence/security review is recorded, and the UI does not claim more than the system actually did. A blueprint or placeholder is not a completed integration.


## Free-first Reel implementation status (December 2026)
- Implemented on the Android feature branch: Reel Studio route, video picker, on-device Media3 Transformer export, vertical 1080×1920 crop/scale and private app Movies output.
- Not yet implemented: direct text-to-video / image-to-video model inference. No genuinely free, production-ready API is configured. On-device open models reviewed require multi-gigabyte model packs and/or flagship-class hardware; do not silently download them or burden entry-level Android phones.
- Next acceptance gates: CI build/test, test with short/long and landscape/portrait phone videos, add multi-clip composition, caption/voice-over layers, and only then connect a server-side AI video provider with a hard free-credit budget.


## Reel Studio implementation update
- Multi-clip picker and concatenated sequence via Media3 Composition.
- Optional on-screen caption overlay via Media3 OverlayEffect/TextOverlay.
- Optional device-local Hindi TTS voice-over; generated audio is passed as a separate audio sequence.
- Completed MP4 is copied into Android Gallery → Movies → MyThikana on Android 10+; private app storage remains the fallback.
- Gemini-powered Hinglish script/scene planning with explicit truthfulness guardrails.
- AI script generation requires a configured Gemini API key. Text-to-video model footage remains unavailable until a separately reviewed, affordable/free model provider or a device-fit on-device engine is chosen.
