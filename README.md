# Krikbuzz Live

Krikbuzz Live is a real-time cricket match centre in development. It aims to bring match information, AI-assisted insights and a shared fan experience into one match-day companion. The current implementation includes a persisted demo match, scheduled ball simulation, WebSocket updates with REST recovery, event-triggered commentary, Ask the Match, fan predictions and match-specific discussion.

## Problem statement

Cricket fans often follow scores, context and community across separate experiences. Krikbuzz Live is intended to bring those parts of the match-day experience closer together, with an incremental, dependable full-stack foundation.

## Project objectives

- Keep the React client and Spring Boot API independently structured.
- Establish a responsive product experience and reusable frontend layout.
- Persist match and delivery data and apply cricket scoring rules consistently.
- Expose REST APIs for match summaries and ball history.
- Configure MySQL without committing credentials.
- Expand the product in phases without presenting planned features as implemented.

## Technology stack

| Area | Technologies |
| --- | --- |
| Frontend | React, Vite, JavaScript, React Router, Axios, CSS |
| Frontend tests | Node.js test runner, Vitest, Testing Library, jsdom |
| Backend | Java 17+, Spring Boot, Spring Web, Spring Data JPA, Bean Validation, Maven |
| Database | MySQL 8+, Flyway schema migrations |
| Backend tests | JUnit, Spring Boot Test, Mockito, H2 test profile |
| Integrations | Spring Security, HS256 Bearer JWT, Spring WebSocket, Google Gemini API (optional, server-side) |
| Planned integrations | Redis pub/sub & distributed rate limiting for multi-instance scaling |

## Project structure

```text
krikbuzz-live/
├── frontend/
│   ├── src/
│   │   ├── app/                 # Router, shell, layouts and error boundaries
│   │   ├── modules/             # Feature-owned pages, components, hooks, routes and styles
│   │   │   ├── home/
│   │   │   ├── matches/
│   │   │   ├── live-score/
│   │   │   ├── commentary/
│   │   │   ├── ask-match/
│   │   │   ├── predictions/
│   │   │   └── discussions/
│   │   ├── components/          # Shared UI, navigation and feedback components
│   │   ├── services/            # Central Axios API and WebSocket clients
│   │   ├── hooks/               # Shared health hook
│   │   ├── utils/               # Score and delivery presentation helpers
│   │   └── styles/              # Design tokens, typography, global and shared styles
│   ├── tests/                   # Node unit tests and rendered Vitest UI tests
│   ├── .env.example
│   └── vite.config.js
├── backend/
│   ├── .mvn/wrapper/            # Maven Wrapper configuration pinned with SHA-256
│   ├── mvnw / mvnw.cmd          # Cross-platform Maven 3.9.12 entry points
│   ├── Dockerfile               # Non-root Spring Boot production image
│   ├── .dockerignore            # Excludes local environment files and build output
│   ├── src/main/java/com/krikbuzz/live/
│   │   ├── config/              # Startup initialization
│   │   ├── controller/          # Health, match, history, commentary, Ask, prediction and discussion APIs
│   │   ├── dto/                 # API response DTOs
│   │   ├── entity/              # Match, innings, delivery, commentary, prediction and discussion models
│   │   ├── exception/           # API errors and match-not-found handling
│   │   ├── repository/          # Spring Data JPA repositories
│   │   ├── service/             # Scoring, simulation, predictions and AI services
│   │   └── websocket/           # Match-scoped WebSocket event delivery
│   ├── src/main/resources/db/migration/
│   ├── src/main/resources/application-prod.properties
│   ├── src/test/
│   ├── .env.example
│   ├── public/_redirects        # SPA route fallback for static hosting
│   ├── vercel.json              # Vercel SPA rewrite for client-side routes
│   └── pom.xml
├── ARCHITECTURE.md
├── .github/workflows/           # MySQL-backed verification and artifact builds
└── .gitignore
```

## Features and implementation status

### Phase 1 — completed

- React/Vite application, React Router routes, shared responsive layout and landing page.
- Centralized Axios client, configurable Vite development proxy, and backend health indicator.
- Spring Boot health endpoint: `GET /api/health`.
- MySQL connection settings from environment variables and Git ignore rules for local secrets/build outputs.

### Phase 2 — implemented

- JPA `Match` and `BallDelivery` entities, match foreign key, and database uniqueness for `(match_id, sequence_number)`.
- Flyway migration for `cricket_matches` and `ball_deliveries`; Hibernate validates the migrated schema.
- Idempotent startup handling for the `demo` match; its current cycle and sequence are retained on restart, and a completed demo begins a new cycle without deleting past innings or deliveries.
- Three-second scheduled demo delivery simulation, transactionally persisting each delivery and score update.
- Cricket run/extras, wicket, legal-ball, over and run-rate calculations.
- `GET /api/matches` and `GET /api/matches/{id}/balls?since=0`.
- Frontend match scoreboard and recent deliveries fetched from the API and refreshed by REST polling.
- Unit and H2-backed API integration tests are included. The dedicated MySQL migration verification is documented in Phase 8.

### Phase 2.1 — implemented

- Configurable limited-overs match format (demo defaults to 20 overs and two innings), persisted innings summaries, target and final result.
- Innings end after the configured legal-ball limit or ten wickets; a chase ends when the target is reached. Ties are recorded.
- Persistent demo striker, non-striker, next batter and bowler rotation; wide/no-ball deliveries remain illegal, byes/leg-byes count as legal, and consecutive overs use different bowlers.
- Finite non-demo matches remain terminal. The configured demo starts a new two-innings cycle after completion or restart while preserving history and an increasing delivery sequence.
- Ball history is bounded to 1–100 results per request, uses an exclusive `cursor` (with legacy `since` support), and returns `nextCursor` and `hasMore`.
- The frontend opens history near the latest eight deliveries, consumes additional pages when needed, and shows target/completion details from the API.
- Added lifecycle, pagination and player-rotation tests; focused H2-backed lifecycle/API tests pass with the VS Code Java test runner.

### Phase 3 — implemented; live server verification pending

- Spring WebSocket endpoint `/ws?matchId={id}&since={seq}` sends delivery messages with `type: "ball"` and ordered lifecycle events after transaction commit.
- The React match centre subscribes from its last confirmed delivery sequence, applies ordered updates once, reconnects with backoff and retrieves missed history over REST.
- REST polling remains active while disconnected and during history recovery.
- Added event serialization/publication and frontend state-update tests. Focused frontend tests pass with Node's built-in test runner.

### Phase 3.1 — implemented

- Score snapshots and delivery cursors are merged monotonically; duplicate/out-of-order lifecycle events are buffered and reconciled with REST recovery.
- Events received during initial loading or an active recovery are retained until delivery history is contiguous.
- Reconnect recovery preserves innings completion and terminal match results.
- Focused frontend tests cover loading/recovery races, duplicate/out-of-order events and disconnect/reconnect completion scenarios.

### Phase 4 — implemented; live Gemini verified, with Free Tier quota limits

- Every persisted delivery triggers concise commentary generation asynchronously after the scoring transaction commits. Innings completion and match results also produce commentary.
- Commentary is stored with its match, delivery sequence, over/ball context, event type and source. A database uniqueness constraint and in-process deduplication prevent duplicate event rows.
- Gemini is an optional backend provider. If disabled, unconfigured or unavailable, verified-data deterministic commentary is stored instead. Generated numeric claims not present in the supplied match context are rejected in favor of fallback text.
- `GET /api/matches/{id}/commentary?limit=20` returns bounded, newest-first commentary. Newly persisted entries are also sent through the existing match WebSocket.
- The frontend shows newest-first commentary, event/delivery context and whether the source was Gemini-assisted or deterministic fallback. REST retrieval recovers entries missed during disconnects.
- H2/provider and frontend merge tests are included. Live Gemini commentary was observed in production. The Free Tier daily request quota can be exhausted, after which deterministic fallback is used until quota becomes available again.

### Phase 5 — Ask the Match implemented; live Gemini verified, with provider quota limits

- `POST /api/matches/{id}/ask` accepts a validated question and loads the match snapshot, completed innings and latest ten persisted deliveries.
- Answers can explain the current score, wickets, overs, required runs and required run rate. The AI prompt is restricted to the loaded match facts; responses containing unverified numeric claims use a deterministic answer instead.
- Ask the Match reuses the backend Gemini client. If Gemini is disabled or unavailable, a deterministic answer is returned from the same persisted context.
- The React match centre provides suggested questions, loading/error states and a session-local conversation. Conversation history is held in page state only and is not stored in the database.
- Tests cover API behavior, known match context, missing matches, provider failures and frontend conversation state. A live Gemini answer was observed in production. During a later check, Google's API returned HTTP 429 RESOURCE_EXHAUSTED for the Free Tier daily quota, so Ask used its grounded deterministic fallback.

### Phase 6 — Fan Predictions and Leaderboard implemented

- The React frontend uses authenticated user accounts (`app_users` + `fan_participants`) for predictions, chat, discussion, and Ask the Match; legacy browser-local IDs are no longer trusted by write endpoints.
- A participant may submit one prediction per match cycle, innings and over, before the first delivery of that over. Open-window responses identify the upcoming over and its closing condition.
- Each prediction chooses one total-runs bucket for the over (including extras): 0–5, 6–10 or 11+. Exact bucket earns 10 points, an adjacent bucket earns 3 and all other buckets earn 0. Wicket picks are retained for display and leaderboard tie-breaking; they do not earn points.
- Predictions resolve from persisted deliveries after six legal balls or when the innings ends early. Wide/no-ball totals are included, but those deliveries do not count toward the six-ball boundary. A persisted `resolved` guard and row lock prevent repeat scoring.
- Match-scoped leaderboard rows are ordered by points, correct run buckets, correct wicket picks, then participant ID. Results are published as `PREDICTION_RESOLVED` events over the existing match WebSocket.
- The frontend exposes the prediction window, local participant's submitted/results history and the match leaderboard. It consumes live results and refreshes the REST snapshot during reconnect/fallback polling.
- Startup repairs invalid legacy demo overs/innings metadata and restores a missing current-innings snapshot without deleting delivery history or replacing persisted score fields. Ask the Match's deterministic fallback answers supported score, run-rate, wickets, overs, recent-delivery and result questions.
- Focused backend tests cover deadline/duplicate submission, illegal deliveries, early innings resolution, point totals, ranking, event publication, legacy-state repair, Ask fallback and simulated key-moment commentary. Frontend state tests cover participant persistence and live/recovery result merging.

### Phase 7 — Match Discussion implemented; live server verification pending

- Match-specific discussion messages and replies are persisted in the Flyway V5 `match_discussion_messages` table, scoped to an existing match and linked to the authenticated user's `fan_participants` record.
- Messages are limited to 500 characters. Message and reply APIs require Bearer auth and validate content and match/parent-message scope; discussion remains open after a match completes. The shared `ChatModerationService` applies a strengthened local filter plus optional Gemini AI moderation (HTTP `422` for abuse) and a per-user **5 messages per 10 seconds** sliding-window limiter (HTTP `429` with `Retry-After`). Both discussion and `POST /api/matches/{id}/chat` share this moderation service and quota.
- `GET /api/matches/{id}/discussion?limit=20` returns newest-first bounded pages. `beforeId` pages older messages, while `afterId` recovers newer persisted messages after reconnect. The page includes `hasMore` and `nextCursor`.
- New messages and replies are emitted as `DISCUSSION_MESSAGE` events through the existing match WebSocket only after their persistence transaction commits. The frontend merges by persisted message ID, recovers missed messages using REST and supports loading older messages.
- A non-destructive fresh-demo workflow supports `DEMO_MATCH_ID=demo-<unique-suffix>`; on startup, previous live `demo` runs are archived without deleting their scores, innings or deliveries. The legacy `31.1/20` display came from 187 persisted legal balls exceeding a 20-over format. Historical cycles are retained; only invalid current-cycle metadata is repaired.
- H2 integration and frontend state tests cover API validation, replies, pagination, completed-match discussion, moderation responses, event payloads and deduplication. MySQL migration execution is not verified for this Round 2 change.

### Implemented auth, roles, and future scaling

- User registration/login, BCrypt password hashing, HS256 Bearer JWT authentication, server-enforced `fan`/`admin` roles, and admin-only `POST /api/matches/{id}/simulate` are **implemented** (see `M1` below).
- Multi-instance scaling (Redis pub/sub WebSocket hub, distributed rate limiting, distributed simulator sequence allocation) and dedicated auth/Ask rate limiting remain planned future enhancements.

### Round 2 compliance work — implemented with listed verification limits

- The demo match keeps ID `demo`, rolls over to new cycles after a completed result, preserves completed innings and deliveries, and advances the sequence across cycle boundaries. Startup leaves a live cycle intact and starts a fresh cycle when persisted state is terminal.
- Live deliveries use `/ws?matchId=demo&since=<seq>` and serialize as `{ "type": "ball", "matchId": "...", "seq": 123, "delivery": { ... }, "score": { ... } }`. Persisted replay is sequence-ordered and drains events created while replay runs before switching to live delivery. Replay `score` is null; clients reconcile score snapshots through REST.
- `GET /api/matches/{id}/balls?since=<seq>` keeps the exclusive sequence cursor and returns `{ "balls": [...] }` plus the existing pagination metadata.
- `POST /api/matches/{id}/chat` accepts `{ "text": "..." }`; existing discussion posts and replies are also moderated. Optional Gemini moderation supplements the local phrase filter. The in-memory limiter remains per process.
- Predictions use the three required run buckets, close when the target over begins, and award 10 exact / 3 adjacent / 0 otherwise. Persisted delivery rows resolve windows and publish results to the live event stream.
- Commentary and Ask use persisted match context and `gemini-3.5-flash-lite` by default. Generated and deterministic sources are explicitly distinguished (`Live Gemini AI` vs `Deterministic fallback`). Ask the Match calculates `"Who is the top scorer?"` from persisted `ball_deliveries` (`SUM(runs)` off the bat, excluding extras, scoped to cycle and innings) and refuses unsupported metadata/player statistics. Because Google's Free Tier enforces **15 RPM** while the demo simulator emits **20 balls/min**, `GeminiCommentaryProvider` caps automatic commentary at `8/min` (`8s` routine / `4s` key-moment spacing, `30s` cooldown on `429`) so Ask the Match and moderation always retain quota headroom; paid tiers can set both env vars to `0` for AI commentary on every ball.
- Full backend H2 run (**94 / 94 passed**) covers multi-cycle rollover/restart, REST contract boundaries, auth/role enforcement, prediction bucket scoring, chat `422`/`429` (`5/10s`), top-scorer grounding, WebSocket replay/reconnect, and a local 50-subscriber fanout (**34 ms**). Live Railway verification on `wss://krikbuzz-live-production-b9d305b8.up.railway.app` confirmed ordered replay (`[18994, 18995, 18996]` for `since=18993`) and **50/50** connected clients receiving live `seq=19008` with a **33 ms** first-to-last arrival spread (`P50: 16 ms`, `P95: 33 ms`).
- Live isolated MySQL execution of `-Pmysql-it` has not been run from this local machine; Railway runs Flyway on startup against its deployed database.

### Round 2 requirement matrix (original M1–M7 numbering)

Status reflects verified evidence in this workspace, not unverified live cloud checks.

| Requirement | Status | Evidence | Remaining / production verification |
| --- | --- | --- | --- |
| M1 — Auth and roles | Complete (local + live fan/unauth verified) | `AuthAndRoleApiIntegrationTest` verifies BCrypt hashing, `fan` default role, `409` duplicate email, `401` invalid/expired/tampered/`alg:none`/trailing-dot tokens, `bearer` case-insensitivity, BCrypt 72-byte `400`, and `/simulate` (`401`/`403`/`200`/`409`/`404`). Live Railway check confirmed `POST /api/matches/demo/simulate` unauth `401`, signup `201` (`fan` role even when `"role":"admin"` supplied), duplicate `409`, login `200`, `/me` `200`, and fan `/simulate` `403`. | Verify admin `POST /api/matches/demo/simulate` (`200`) with your configured Railway admin credentials; keep `JWT_SECRET` set in Railway. |
| M2 — Live scoreboard | Complete locally and live verified | `CricketScoringServiceTest`, `MatchSimulationServiceTest`, `DemoPlayerRotationServiceTest`, and `MatchApiIntegrationTest` verify runs, extras, wickets, legal overs, run rate, innings transitions, ties, chases, and cycle rollover. Railway check observed 6 contiguous balls (`19594`–`19599`, `3088–3773 ms` client arrival gaps) and rollover from `cycle 74` (`seq=18996`) to `cycle 75` (`seq=19593`). The simulator uses a 3-second fixed-rate schedule. After the Railway restart, the demo resumed with an increasing `lastDeliverySeq`. | None for core scoring, sequence, and restart checks. |
| M3 — WebSocket replay | Complete (local + live 50-client spread) | `MatchLiveTransportIntegrationTest` verifies ordered sequence replay on `/ws?matchId={id}&since={seq}` before live deliveries and local 50-subscriber fanout (**34 ms**). Live Railway check confirmed ordered replay (`since=18993` → `[18994, 18995, 18996]`) and **50/50** already-connected clients receiving `seq=19008` with **33 ms** first-to-last arrival spread (`P50: 16 ms`, `P95: 33 ms`). | Client spread does not measure clock-synced one-way server-to-client latency (ball events carry no server timestamp); Redis pub/sub is required before scaling past 1 replica. |
| M4 — Predictions and leaderboard | Complete (local + live end-to-end verified) | `FanPredictionApiIntegrationTest` verifies buckets `0-5`, `6-10`, `11+`, locks, duplicates, illegal deliveries, early innings resolution, `10`/`3`/`0` scoring, and ranking. Live Railway check completed a full cycle: `open` (`overNumber: 13`) → `POST` bucket `1` (`6-10`) `200` → duplicate `409` → over resolved (`actualRuns: 2`, bucket `0`, **`pointsAwarded: 3`**) → appeared at rank `#2` on live leaderboard. | None for core flow. |
| M5 — Fan chat | Complete (local + live verified) | `ChatModerationServiceTest`, `GeminiChatModeratorTest`, and `MatchDiscussionApiIntegrationTest` cover `5/10s` sliding window, concurrent bursts, skipping Gemini when limited, match/parent check before quota, local/mocked AI moderation (`422`), and `AFTER_COMMIT` WS broadcast. Live Railway check confirmed abusive `"go die"` → **`422`** and 6 rapid posts → **`1:200, 2:200, 3:200, 4:200, 5:200, 6:429 (Retry-After: 9)`**. | In-memory limiter is single-instance (not shared across replicas). |
| M6 — AI features | Implemented; live Gemini verified, current Free Tier quota exhausted | `CommentaryGenerationServiceTest` and `CommentaryApiIntegrationTest` verify async after-commit commentary, idempotency, numeric-claim guardrail, and deterministic fallback. `AskMatchServiceTest` and `AskMatchApiIntegrationTest` verify top-scorer grounding, refusal of unsupported statistics, and provider-failure fallback. Live Gemini Ask and commentary responses were observed. The latest Google API check returned HTTP 429 `RESOURCE_EXHAUSTED` for the 500 requests/day Free Tier cap. | Ask and commentary currently use deterministic fallback while daily quota is exhausted. Free Tier quota and the 8/min commentary cap do not provide Gemini output for every 3-second delivery. A higher-quota tier is needed for that requirement. |
| M7 — Product quality | Complete (automated + live mobile verified) | Responsive landing page, auth-gated routes, simplified header (`Dashboard` + `Explore matches`), removed bottom backend health widget, loading/empty/error states, `aria-live` updates, keyboard tabs, `React.lazy`, error boundaries. Live `390x844` mobile check verified Landing, Login, Dashboard, Scoreboard, Commentary, Ask, Predictions/Leaderboard, and Discussion with zero page-level horizontal overflow. Mobile tab wrapping, `"1 match"` pluralization, and collapsible historical cycles in `InningsSummary` are committed (`d37f2e3`) and deployed. | None for core UI checks. |

### Phase 8 — Workflow verification

- Added an H2-backed cross-feature test covering prediction submission, scoring, leaderboard results, match completion, discussion and Ask the Match.
- Added a random-port HTTP/WebSocket integration test for committed discussion events.
- Integration tests clear their shared in-memory data in dependency order before each test.
- Added a `mysql-it` profile that runs Flyway validation and Hibernate schema validation against MySQL, and asserts the expected migrated tables and discussion foreign keys.
- Added a Maven Wrapper pinned to Maven 3.9.12 with a checked distribution SHA-256, and set a fixed Maven output timestamp for repeatable JAR packaging.
- Added a GitHub Actions workflow using a fresh MySQL 8.0.45 service, Java 21, Node 22.12.0 and `npm ci`. It runs backend/frontend checks, compares two backend JAR builds byte-for-byte, and uploads the executable API JAR and static frontend bundle.
- The workflow is configured to run a fresh-schema MySQL test, but its latest GitHub Actions result was not verified as part of this task. H2 tests disable Flyway.

### Phase 10 — Hosting and deployment preparation

- Added a production Spring profile with proxy-aware forwarding, graceful shutdown, fail-fast Flyway validation and optional separate migration credentials.
- Added exact-origin REST CORS configuration alongside the existing WebSocket origin allowlist.
- Backend listens on the hosting platform's `PORT` (falling back to `SERVER_PORT`/8080); the Docker image runs as a non-root user.
- Frontend WebSocket URL construction now preserves `wss://` and upgrades HTTPS API origins to secure WebSockets. Production API and socket URLs are build-time environment settings.
- Added static-host SPA rewrites and documented a Cloudflare Pages + Railway/MySQL deployment path.
- Deployment has not been run against a hosting account. Container build and deployed smoke tests remain pending.

### Frontend redesign — implemented

- Replaced the original single-page presentation with a feature-based React structure, centralized lazy routes, shared app shell, route-level loading states and top-level/feature error boundaries.
- Added the dashboard and match list from actual API data, plus a match-detail route with scorecard/innings summaries, live scoreboard, recent deliveries, commentary, Ask the Match, predictions and discussion tabs.
- Added a reusable navy/charcoal design system with emerald-lime accents, responsive layouts, visible keyboard focus, reduced-motion support and semantic loading/empty/error states.
- Kept score data, status badges and links API-backed. The current backend does not expose venues, scheduled fixtures, or individual batting/bowling scorecards; those are not fabricated. Archived legacy overs are labelled as recorded history and not rewritten.
- Added React Testing Library/Vitest/jsdom checks for navigation, lazy fallbacks, error boundaries, empty/error states, match cards, scoreboards, live score rerendering, selected match routes, historical overs, completed innings and 404 navigation.
- Local frontend verification for this redesign: 20 Node unit tests and 10 rendered UI tests passed; Oxlint and Vite production build passed. Desktop and mobile dashboard/match routes were checked in the browser with no horizontal overflow at 320px.

The demo scoreboard is generated by the backend. The frontend does not contain hardcoded live score values.

## Prerequisites

- Node.js 20.19+ or 22.12+ and npm (Vite 8 requirement).
- JDK 17 or newer.
- MySQL 8.0+ (or a compatible MySQL server).

Maven is downloaded by the project wrapper on first use; no system Maven installation is needed.

Confirm versions:

```powershell
node --version
npm --version
java -version
mysql --version
Set-Location backend
.\mvnw.cmd --version
Set-Location ..
```

## Installation instructions

Install the frontend dependencies from the repository root:

```powershell
Set-Location frontend
npm ci
Set-Location ..
```

Create the `krikbuzz_db` database as described below. For backend configuration, either copy `backend/.env.example` to `backend/.env` (the project includes the `spring-dotenv` integration) or set the variables in the PowerShell process that launches Spring Boot. Never commit a populated `.env` file.

## Frontend setup and execution

From the repository root:

```powershell
Copy-Item frontend\.env.example frontend\.env
Set-Location frontend
npm run dev
```

Open the Vite URL printed in the terminal (normally `http://localhost:5173`). The Vite proxy forwards `/api` requests to `http://localhost:8080` by default. Change `VITE_BACKEND_URL` in `frontend/.env` to use a different local API host. `VITE_API_BASE_URL` is the centralized Axios prefix and should normally remain `/api`.

Lint and build:

```powershell
npm run lint
npm run build
```

## Backend setup and execution

Start the MySQL 8 service first. Then run the API from the `backend` directory:

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/krikbuzz_db'
$env:DB_USERNAME = 'krikbuzz_app'
$env:DB_PASSWORD = 'replace-with-your-local-password'
Set-Location backend
.\mvnw.cmd spring-boot:run
```

The API listens on the hosting platform's `PORT` when present, then `SERVER_PORT`, then port `8080`. The startup runner creates the configured demo match only if it is absent. By default its ID is `demo`; previous active demo runs are archived when a different `DEMO_MATCH_ID` is configured. Flyway applies the schema migrations, then Hibernate validates the schema. The simulator begins after startup and attempts a delivery every three seconds; after a cycle completes, the demo begins another cycle while preserving history and sequence. REST and WebSocket origins are configured with `CORS_ALLOWED_ORIGINS` and `WEBSOCKET_ALLOWED_ORIGINS`.

To start a fresh demo without deleting existing data, configure a new ID and restart the backend, for example `$env:DEMO_MATCH_ID = 'demo-run-20260601'`. IDs must be `demo` or start with `demo-` and contain only letters, digits, underscores or hyphens. The previous live demo is marked `ARCHIVED`; persisted match, innings and delivery records remain available. Use a different unique suffix for each new run.

Delivery commentary and deterministic fallback are enabled by default. Ask the Match uses deterministic answers unless Gemini is enabled. Set `GEMINI_AI_ENABLED=true` and `GEMINI_API_KEY` in `backend/.env` or the backend process environment to enable Gemini for Ask the Match. Set `AI_COMMENTARY_ENABLED=true` as well if Gemini-generated commentary is wanted. Never put the key in `frontend/.env` or a `VITE_*` variable. `GEMINI_MODEL` may select another supported model. Set `COMMENTARY_GENERATION_ENABLED=false` to suspend automatic commentary generation while retaining the read API.

Set `AI_MODERATION_ENABLED=true` and `GEMINI_API_KEY` on the backend to send chat messages to Gemini for content classification. If the provider is unavailable, the local phrase filter remains active. Live Gemini moderation requires a configured key and has not been verified against the external service.

Disable simulation for a local session by setting `SIMULATOR_ENABLED=false`. The API remains available, but there is no endpoint to manually add deliveries.

## Reproducible deployment builds

The backend wrapper pins Maven 3.9.12 and verifies the downloaded distribution with the SHA-256 in `backend/.mvn/wrapper/maven-wrapper.properties`. The Maven build pins its JAR plugin and normalizes archive timestamps. The frontend is installed from its lockfile with `npm ci`.

Build locally from the repository root:

```powershell
Set-Location backend
.\mvnw.cmd --batch-mode clean package
Set-Location ..\frontend
npm ci
npm run build
```

The backend artifact is `backend/target/krikbuzz-live-api-0.1.0-SNAPSHOT.jar`; the static frontend bundle is in `frontend/dist/`. The `Verify and package` GitHub Actions workflow runs tests, confirms two backend JAR builds are byte-identical, and uploads both artifacts. The workflow itself has been added but has not yet run on GitHub.

## Hosting and deployment

### Recommended hosting layout

| Component | Recommendation | Configuration |
| --- | --- | --- |
| React/Vite frontend | Cloudflare Pages | Build from `frontend/`; publish `dist/`; the included `_redirects` file supports React Router paths. |
| Spring Boot API | Railway service using `backend/Dockerfile` | Assign a custom HTTPS domain, set the `/api/health` health check, and run exactly one replica. Railway also supports other Docker hosts. |
| MySQL | A managed MySQL service in the backend's region (Railway MySQL for a one-project setup, or Aiven/AWS RDS) | Use private networking where available, automated backups, TLS, and a dedicated account. |

For Vercel, set the project root to `frontend` and the output directory to `dist`. The included `frontend/vercel.json` serves `index.html` for client-side routes such as `/matches/demo` on direct visits and refreshes. Redeploy after changing the configuration, then open a nested route in a new tab to verify it.

Keep the API and database in the same region and avoid a public MySQL listener. The simulator, WebSocket sessions, and chat rate limiter are currently single-instance/in-memory, so keep the API at one replica until Redis pub/sub and a distributed limiter are added. Authentication and server-enforced roles are implemented; verify `JWT_SECRET`, `ADMIN_EMAIL`, and `ADMIN_PASSWORD` in Railway before public use.

### Backend service

Create a container service from the repository with `backend` as its build context/root. Set the health check path to `/api/health`; the image starts with the `prod` Spring profile and binds to the platform-provided `PORT`. For Railway, configure the service to use `backend/Dockerfile` and set one replica.

Set these backend environment variables in the hosting dashboard (not in the frontend build settings):

| Variable | Required | Notes |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Recommended: `prod` | Enables graceful shutdown, trusted proxy headers, Flyway validation and production migration settings. The Docker image defaults to `prod`. |
| `DB_URL` | Yes | JDBC URL for the managed MySQL database, e.g. `jdbc:mysql://<private-host>:3306/<database>?sslMode=REQUIRED` when the provider supports TLS. Follow the provider's certificate/TLS requirements. |
| `DB_USERNAME`, `DB_PASSWORD` | Yes | Runtime datasource credentials; store as secret variables. |
| `DB_MIGRATION_USERNAME`, `DB_MIGRATION_PASSWORD` | Optional | Dedicated Flyway account; if omitted, Flyway uses `DB_USERNAME`/`DB_PASSWORD`. Grant the Flyway account migration DDL privileges and keep the runtime account limited to required DML privileges. |
| `PORT` | Platform-provided | Spring Boot binds to it; otherwise the local fallback is `SERVER_PORT` or `8080`. |
| `CORS_ALLOWED_ORIGINS` | Yes for a separate frontend domain | Comma-separated exact browser origins, e.g. `https://krikbuzz.pages.dev,https://www.example.com`; no paths or trailing slash. |
| `WEBSOCKET_ALLOWED_ORIGINS` | Yes for a separate frontend domain | Set to the same exact origins as `CORS_ALLOWED_ORIGINS`. |
| `SIMULATOR_ENABLED` | Usually `true` | Set to `false` only when intentionally disabling demo scoring. |
| `DEMO_MATCH_ID` | Optional | Defaults to `demo`; choose a unique `demo-*` ID to start a fresh demo without deleting previous match history. |
| `GEMINI_AI_ENABLED`, `AI_COMMENTARY_ENABLED`, `GEMINI_API_KEY` | Optional | Keep disabled unless Gemini is configured; the API key is server-only and must never be set as a `VITE_*` value. |

Flyway is enabled at application startup. The configured database account must be able to apply migrations (or provide the optional dedicated migration account). Hibernate then validates the resulting schema. Startup and the platform health check fail if the database is unreachable, migration validation fails, or the schema does not match the entities. Take a database backup before the first deployment; Flyway migrations are not automatically rolled back on application rollback.

### Frontend static site

Create a Cloudflare Pages project from the same repository with `frontend` as the root directory, `npm ci && npm run build` as the build command, and `dist` as the output directory. Set these **build-time, public** variables in Pages:

```text
VITE_API_BASE_URL=https://api.example.com/api
VITE_WEBSOCKET_BASE_URL=https://api.example.com
```

Replace the example host with the deployed API domain. The WebSocket client upgrades the HTTPS origin to `wss://`. `VITE_BACKEND_URL` is only used by the local Vite development proxy and does not configure production requests. Redeploy the frontend after changing either `VITE_*` value; they are embedded into the static build and must not contain secrets.

### Startup and smoke checks

1. Provision the managed MySQL database, create the runtime/migration users, enable backups, and configure the provider's TLS requirements in `DB_URL`.
2. Deploy the backend container with the variables above. Inspect startup logs for successful Flyway migration/validation and Hibernate schema validation. Keep one replica.
3. Confirm `https://<api-domain>/api/health` returns HTTP 200 and `{"status":"ok"}`; confirm `/api/matches` returns the persisted demo match.
4. Configure the frontend's build-time API/WebSocket origins and deploy the Pages site.
5. In browser developer tools, confirm REST requests use HTTPS, the socket connects to `wss://<api-domain>/ws?matchId=demo&since=<seq>`, and new delivery events arrive. Verify reconnect recovery after a controlled backend restart.
6. Confirm database rows survive a backend restart before inviting users.

Railway (backend + MySQL) and Vercel (frontend) are deployed. Live HTTPS health/CORS checks, ordered WebSocket replay, live Gemini responses, and a 50-client WSS fanout check (`33 ms` first-to-last spread) have been executed; full authenticated M4/M5/M7 live walkthroughs and an isolated local `-Pmysql-it` run remain noted in the verification matrix.

## MySQL database configuration

Create the database and a dedicated local application user using a MySQL client:

```sql
CREATE DATABASE krikbuzz_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER 'krikbuzz_app'@'localhost'
  IDENTIFIED BY 'replace-with-your-local-password';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
  ON krikbuzz_db.* TO 'krikbuzz_app'@'localhost';
```

The MySQL account needs the DDL privileges for Flyway to create the match, delivery, innings and commentary tables. Scope credentials to this local development database and use an appropriately managed account in deployment.

### Database tables

| Table | Purpose |
| --- | --- |
| `cricket_matches` | Match identity, teams, format, lifecycle, current innings score and player rotation state |
| `match_innings` | Persisted score and completion/result state for each innings |
| `ball_deliveries` | Every delivery, including illegal deliveries; each row references a match |
| `match_commentary` | Event-triggered commentary associated with a persisted delivery sequence |
| `app_users` | Authenticated user accounts (`email`, BCrypt `password_hash`, `name`, `role` `FAN`/`ADMIN`, linked `participant_id`) |
| `fan_participants` | Participant display names and IDs linked to `app_users` (plus legacy demo IDs) |
| `match_predictions` | Per-participant innings/over predictions and their persisted resolution/points |
| `match_leaderboard_entries` | Per-match points and accuracy counters used to rank participants |
| `match_discussion_messages` | Match-scoped messages and replies with participant, parent-message and timestamp references |

`ball_deliveries` has a database-level unique constraint on `(match_id, sequence_number)`. Sequence numbers advance for every recorded delivery. Over/ball position is based on legal balls; a wide/no-ball repeats the next legal ball position. Flyway migrations live under `backend/src/main/resources/db/migration/`.

## Environment variables

| Variable | Used by | Purpose | Example |
| --- | --- | --- | --- |
| `DB_URL` | Backend | JDBC URL | `jdbc:mysql://localhost:3306/krikbuzz_db` |
| `DB_USERNAME` | Backend | MySQL application username | `krikbuzz_app` |
| `DB_PASSWORD` | Backend | MySQL password | Set locally; never commit |
| `DB_MIGRATION_USERNAME` | Backend | Optional dedicated Flyway migration username | Falls back to `DB_USERNAME` |
| `DB_MIGRATION_PASSWORD` | Backend | Optional dedicated Flyway migration password | Falls back to `DB_PASSWORD` |
| `PORT` | Backend | Hosting platform HTTP port | Platform-provided |
| `SERVER_PORT` | Backend | Local HTTP port fallback when `PORT` is absent | `8080` |
| `SPRING_PROFILES_ACTIVE` | Backend | Spring profile; use `prod` when deployed | `prod` |
| `CORS_ALLOWED_ORIGINS` | Backend | Exact origins allowed to call the REST API | Frontend HTTPS origin(s) |
| `WEBSOCKET_ALLOWED_ORIGINS` | Backend | Exact origins allowed to open match sockets | Same as CORS origins |
| `SIMULATOR_ENABLED` | Backend | Enable/disable scheduled demo simulation | `true` |
| `DEMO_OVERS_LIMIT` | Backend | Configured demo overs per innings (1–50) | `20` |
| `DEMO_INNINGS_LIMIT` | Backend | Demo innings count (1–2) | `2` |
| `DEMO_MATCH_ID` | Backend | Match ID used to initialize/simulate the demo (`demo` or `demo-*`) | `demo` |
| `WEBSOCKET_ALLOWED_ORIGINS` | Backend | Comma-separated browser origins allowed to connect to WebSockets | `http://localhost:5173,http://127.0.0.1:5173` |
| `JWT_SECRET` | Backend | HS256 signing key (at least 32 bytes; required in production so tokens survive restarts) | Set in hosting secrets |
| `JWT_EXPIRATION_SECONDS` | Backend | Access token lifetime in seconds | `86400` |
| `ADMIN_EMAIL` | Backend | Optional bootstrap admin email (created idempotently on startup) | `admin@example.com` |
| `ADMIN_PASSWORD` | Backend | Optional bootstrap admin password (8–72 UTF-8 bytes) | Set in hosting secrets |
| `ADMIN_NAME` | Backend | Optional bootstrap admin display name | `Match Admin` |
| `COMMENTARY_GENERATION_ENABLED` | Backend | Enable after-commit commentary processing and deterministic fallback | `true` |
| `AI_COMMENTARY_ENABLED` | Backend | Allow Gemini-generated event commentary | `false` |
| `AI_MODERATION_ENABLED` | Backend | Enable Gemini chat content classification | `false` |
| `GEMINI_AI_ENABLED` | Backend | Allow Gemini answers for Ask the Match | `false` |
| `GEMINI_API_KEY` | Backend | Server-side Gemini API key; never expose through `VITE_*` | Set locally when enabling AI |
| `GEMINI_MODEL` | Backend | Gemini model name used by the provider | `gemini-3.5-flash-lite` |
| `VITE_API_BASE_URL` | Frontend | Central Axios API prefix or absolute deployed API base | `/api` or `https://api.example.com/api` |
| `VITE_BACKEND_URL` | Vite dev server | `/api` proxy target | `http://localhost:8080` |
| `VITE_WEBSOCKET_BASE_URL` | Frontend | Optional WebSocket server origin; HTTPS upgrades to WSS | `https://api.example.com` |

Examples are provided in `backend/.env.example` and `frontend/.env.example`. The backend also accepts process environment variables. Do not put credentials in the Vite environment; `VITE_*` values are exposed to browser code.

## API endpoints currently implemented

| Method | Path | Response |
| --- | --- | --- |
| `POST` | `/api/auth/signup` | Public | `201 Created`, `{ "token": "...", "user": {...} }`; always assigns `fan` role server-side (`409` duplicate email, `400` invalid or >72-byte password) |
| `POST` | `/api/auth/login` | Public | `200 OK`, `{ "token": "...", "user": {...} }` (`401` invalid credentials) |
| `GET` | `/api/auth/me` | Bearer token | Current authenticated user profile (`401` if missing/expired/invalid) |
| `POST` | `/api/matches/{id}/simulate` | **Admin only** | Simulates next delivery (`401` unauth, `403` fan, `200` admin `BallResponse`, `409` non-live, `404` missing) |
| `GET` | `/api/health` | Public | `200 OK`, `{"status":"ok"}` |
| `GET` | `/api/matches` | Match summaries with score, format, target, result and persisted innings summaries |
| `GET` | `/api/matches/{id}/balls?cursor={seq}&limit={n}` | Bounded page of deliveries after the exclusive cursor, plus `nextCursor` and `hasMore` |
| `GET` | `/api/matches/{id}/balls?since={seq}` | Legacy exclusive sequence filter; page size defaults to 20 |
| `WS` | `/ws?matchId={id}&since={seq}` | Replays ordered delivery messages after `seq`, then streams new `ball` and lifecycle events |
| `GET` | `/api/matches/{id}/commentary?limit={n}` | Up to 100 newest commentary entries with match/delivery context and source |
| `POST` | `/api/matches/{id}/ask` | Grounded answer using the match snapshot, innings and recent persisted deliveries |
| `GET` | `/api/matches/{id}/predictions/open?participantId={id}` | Current upcoming prediction window and this participant's submission, if any |
| `POST` | `/api/matches/{id}/predictions` | Submit one prediction for a not-yet-started innings/over |
| `GET` | `/api/matches/{id}/predictions/results?participantId={id}` | This participant's prediction history and resolved results |
| `GET` | `/api/matches/{id}/leaderboard?limit={n}` | Match leaderboard, ordered by deterministic ranking tie-breaks |
| `GET` | `/api/matches/{id}/discussion?limit={n}&beforeId={id}` | Newest-first bounded discussion page; `beforeId` loads older messages |
| `GET` | `/api/matches/{id}/discussion?afterId={id}` | Bounded newer-message recovery page after a persisted message ID |
| `POST` | `/api/matches/{id}/discussion` | Post a message with `participantId` and `content` |
| `POST` | `/api/matches/{id}/discussion/{messageId}/replies` | Reply to a message belonging to the same match |
| `POST` | `/api/matches/{id}/chat` | Brief-compatible chat request with `{ "text": "..." }`; 422 for moderated abuse, 429 when rate limited |

Example requests:

```powershell
curl.exe -i http://localhost:8080/api/health
curl.exe -i http://localhost:8080/api/matches
curl.exe -i "http://localhost:8080/api/matches/demo/balls?cursor=0&limit=20"
curl.exe -i "http://localhost:8080/api/matches/demo/balls?since=123"
curl.exe -i "http://localhost:8080/api/matches/demo/commentary?limit=20"
curl.exe -i -X POST http://localhost:8080/api/matches/demo/ask `
  -H "Content-Type: application/json" `
  -d '{"question":"What is the required run rate?"}'
curl.exe -i "http://localhost:8080/api/matches/demo/predictions/open?participantId=local-demo-user-01"
curl.exe -i -X POST http://localhost:8080/api/matches/demo/predictions `
  -H "Content-Type: application/json" `
  -d '{"participantId":"local-demo-user-01","innings":1,"overNumber":0,"predictedRunBucket":1,"wicketInOver":false}'
curl.exe -i "http://localhost:8080/api/matches/demo/predictions/results?participantId=local-demo-user-01"
curl.exe -i "http://localhost:8080/api/matches/demo/leaderboard?limit=20"
curl.exe -i "http://localhost:8080/api/matches/demo/discussion?limit=20"
curl.exe -i -X POST http://localhost:8080/api/matches/demo/discussion `
  -H "Content-Type: application/json" `
  -d '{"participantId":"local-demo-user-01","content":"Great over!"}'
curl.exe -i -X POST http://localhost:8080/api/matches/demo/chat `
  -H "Content-Type: application/json" `
  -d '{"text":"Great over!"}'
```

An unknown match returns `404`; invalid match IDs, negative cursors, or limits outside 1–100 return `400`. A known match with no deliveries returns an empty `balls` array and `hasMore: false`.

The Ask request body is `{"question":"What is the required run rate?"}`; its response contains `answer` and `source` (`GEMINI` or `FALLBACK`). Questions must be nonblank and no longer than 500 characters.

## Simulator and scoring

The scheduled simulator produces dot balls, bat runs, wides, no-balls, byes, leg-byes and wickets using rosters consistent with the batting/bowling sides. Simulation and scoring are independent from commentary generation. Database writes for a delivery and its updated match score share one transaction; commentary generation is dispatched after commit so provider latency cannot hold the scoring transaction open.

Overs are represented as legal balls divided into six-ball overs (for example, 14 legal balls is `2.2`). Wides and no-balls do not count as legal balls; byes and leg-byes do. Run rate is `runs * 6 / legalBalls`, rounded to two decimal places, and is `0.00` before a legal ball is bowled. An innings ends at ten wickets or its configured overs limit. The second innings ends when the chasing team reaches its target or its innings limit; a tied result is persisted. A finite non-demo match receives no further deliveries after completion. For the demo, the completed cycle is persisted before a new cycle is initialized; the old innings and deliveries remain historical.

Prediction deadlines are checked while holding the same match-row lock used by delivery recording. A submission is accepted only for the next over and before any delivery for that over has been persisted. The server aggregates each over's stored `totalRuns` (including extras) and wickets; the window resolves at six legal deliveries or at the end of an innings. Exact run-bucket predictions earn 10 points, adjacent buckets earn 3 and other buckets earn 0. Correct wicket picks do not award points; they are a leaderboard tie-breaker after points and correct run buckets. Predictions, chat, and discussion attribute ownership to the authenticated user's `participantId` derived from the Bearer JWT principal on the server.

Predictions use buckets 0 (0–5 runs), 1 (6–10 runs) and 2 (11+ runs). A prediction is accepted only before the target over begins and one submission is allowed per participant, match cycle, innings and over. The backend resolves a bucket from persisted delivery totals when the over has six legal balls or the innings ends: exact earns 10 points, an adjacent bucket earns 3 and otherwise earns 0. Wicket picks are retained for leaderboard tie-breaking but do not earn points. Wides/no-balls contribute their runs without consuming a legal delivery.

Discussion content is trimmed and capped at 500 characters. Each message may reference a parent in the same match; the database stores parent links and authenticated participant attribution. `beforeId` and `afterId` are exclusive message-ID cursors, and page limits are 1–100. The shared moderation filter rejects abusive content (local NFKC/leetspeak/repeat filter + optional Gemini classification) with HTTP `422` without consuming quota; a per-process, per-authenticated-user sliding-window limiter allows **5 messages per 10 seconds** and responds with HTTP `429` plus `Retry-After`. Because the limiter is in-memory, counters reset on restart and do not coordinate across multiple instances.

The prediction submission endpoint also accepts `{"innings":1,"over":0,"bucket":"6-10"}`. Over numbers are zero-based. When no participant ID is supplied, the response contains a newly generated demo participant ID. Reuse it for subsequent requests to associate predictions with that participant.

## Testing instructions

Frontend:

```powershell
Set-Location frontend
npm run lint
npm test
npm run build
```

Backend tests use an H2 in-memory database, disable the scheduled simulator, and do not require a live MySQL instance:

```powershell
Set-Location backend
.\mvnw.cmd test
```

To validate applied migrations and Hibernate mappings on a disposable MySQL schema, create that schema and a user with migration DDL privileges, then set the backend environment variables to that database before running:

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/krikbuzz_migration_test?allowPublicKeyRetrieval=true&useSSL=false'
$env:DB_USERNAME = 'krikbuzz_test'
$env:DB_PASSWORD = 'replace-with-your-local-password'
Set-Location backend
.\mvnw.cmd --batch-mode -Pmysql-it clean verify
```

The profile runs the normal H2 tests and an additional MySQL test that starts Flyway, validates migration checksums, validates JPA mappings, and checks migrated tables/foreign keys. Use an isolated schema so Flyway cannot apply pending migrations to a database containing application data. The GitHub Actions workflow is configured with a clean MySQL service; no execution of V6 against a live or disposable MySQL schema was performed in this work. H2 tests have Flyway disabled and therefore do not validate MySQL migration syntax or data preservation.

The backend suite covers scoring/overs/run-rate rules, demo initialization idempotence, delivery sequencing, lifecycle transitions, successful chases, ties, player rotation, bounded cursor pagination, API validation, event payloads, commentary fallback/duplicate handling and ordering, Ask the Match context/provider fallback/API validation, prediction deadlines/submission uniqueness/resolution/points/ranking, legacy demo repair, discussion posting/replies/pagination and frontend state merging. H2 tests disable the scheduled simulator and commentary listener; provider behavior is tested with a local fake and does not call Gemini.

For manual runtime verification, start MySQL and Spring Boot, then run the example `curl.exe` requests above. Observe the frontend connection indicator change to live updates; stop the backend WebSocket endpoint to verify automatic reconnection and REST fallback. A local embedded-server test exercised 50 simultaneous WebSocket subscribers; it did not test a deployed host or database.

## AI tools usage log

- Copilot assistance was used to inspect and extend the existing project architecture, implement backend/frontend phases and tests, and update the technical documentation.
- Gemini calls are made only by the optional backend provider when explicitly enabled and configured; otherwise event commentary is deterministic and uses persisted match facts.
- Tests and runtime checks that could not be executed in this environment are explicitly identified below.

## Latest verification results & known limitations

- **Backend (Java 21.0.10, H2 profile):** `.\mvnw.cmd -o test` — **94 / 94 tests passed** (`0` failures, `0` errors, `31.1s`), including:
  - `AuthAndRoleApiIntegrationTest`, `ChatModerationServiceTest`, `GeminiChatModeratorTest`, `GeminiCommentaryProviderTest`, `GoogleGeminiTextGenerationClientTest`, `AskMatchServiceTest`, `AskMatchApiIntegrationTest`, `MatchLiveTransportIntegrationTest` (**34 ms** local 50-subscriber fanout).
- **Live Railway WebSocket check (`wss://krikbuzz-live-production-b9d305b8.up.railway.app`):** ordered replay `since=18993` returned `[18994, 18995, 18996]`, and **50/50** connected clients received live `seq=19008` with a **33 ms** first-to-last client arrival spread (`P50: 16 ms`, `P95: 33 ms`).
- **Gemini Free Tier quota:** At the latest live check, Google's API returned HTTP 429 RESOURCE_EXHAUSTED for its **500 requests/day** project/model cap. The project documents a **15 RPM** limit for `gemini-3.5-flash-lite`, while the simulator produces **20 balls/min** (`3s` interval). Commentary is capped at `8/min` with key-moment priority and a cooldown after 429 responses. A higher-quota tier is needed for Gemini commentary on every 3-second delivery (`0` disables the cap).
- **Frontend:** `npm run lint` (`oxlint`: **0 warnings, 0 errors** across 68 files), `npm test` (**22 / 22** Node unit tests + **15 / 15** Vitest UI tests), and `npm run build` (Vite production build succeeded in **793 ms**).
- **MySQL migration IT (`-Pmysql-it`):** **Not executed in this local session** because no local MySQL server/CLI or disposable test schema is available here. Run `-Pmysql-it clean verify` against an isolated MySQL 8 database (or via the GitHub Actions workflow) to verify Flyway V1–V7.
- **Production verification:** M1 admin role success, M2 live sequence continuity through Railway restart, M3 replay and 50-client spread, M4 live prediction resolution, M5 chat moderation/rate limiting, and M7 mobile layout have been checked live. Client-observed delivery gaps ranged from 3.088–3.773 seconds, so those observations do not independently establish a strict server-side three-second maximum. Gemini has worked live, but its Free Tier daily quota was exhausted at the latest check, so all-ball Gemini commentary is not guaranteed on Free Tier.
- **Documented security/scaling tradeoffs:**
  - If `JWT_SECRET` is unset, `JwtService` generates an ephemeral key on startup with a warning (tokens invalidate on restart). Always set a 32+ byte `JWT_SECRET` in Railway.
  - Stateless JWTs stay valid for `JWT_EXPIRATION_SECONDS` (default 24h) after a user deletion or role demotion (unlike `GET /api/auth/me`, which queries the DB).
  - `/api/auth/login` and `/api/auth/signup` and `/api/matches/{id}/ask` do not yet have dedicated per-IP/per-user rate limiting.
  - The ball simulator, WebSocket hub, and chat rate limiter are single-instance / in-memory; multi-instance scaling requires Redis pub/sub and a distributed limiter/sequence allocator.
  - Gemini moderation fails open to the local filter if the provider returns an error or `finishReason=SAFETY` with empty text (logged as warnings).
