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
| Integrations | Spring WebSocket, Google Gemini API (optional, server-side) |
| Planned integrations | JWT authentication |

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
- Idempotent startup creation of the `demo` match, preserving existing scores and deliveries on restart.
- Three-second scheduled demo delivery simulation, transactionally persisting each delivery and score update.
- Cricket run/extras, wicket, legal-ball, over and run-rate calculations.
- `GET /api/matches` and `GET /api/matches/{id}/balls?since=0`.
- Frontend match scoreboard and recent deliveries fetched from the API and refreshed by REST polling.
- Unit and H2-backed API integration tests are included. The dedicated MySQL migration verification is documented in Phase 8.

### Phase 2.1 — implemented

- Configurable limited-overs match format (demo defaults to 20 overs and two innings), persisted innings summaries, target and final result.
- Innings end after the configured legal-ball limit or ten wickets; a chase ends when the target is reached. Ties are recorded.
- Persistent demo striker, non-striker, next batter and bowler rotation; wide/no-ball deliveries remain illegal, byes/leg-byes count as legal, and consecutive overs use different bowlers.
- Completed matches no longer receive simulated deliveries and remain completed after restart.
- Ball history is bounded to 1–100 results per request, uses an exclusive `cursor` (with legacy `since` support), and returns `nextCursor` and `hasMore`.
- The frontend opens history near the latest eight deliveries, consumes additional pages when needed, and shows target/completion details from the API.
- Added lifecycle, pagination and player-rotation tests; focused H2-backed lifecycle/API tests pass with the VS Code Java test runner.

### Phase 3 — implemented; live server verification pending

- Spring WebSocket endpoint `/ws/matches/{id}` sends JSON delivery, innings-completion and match-completion events after transaction commit.
- The React match centre subscribes to the demo match, applies ordered updates once, reconnects with backoff and retrieves missed history over REST.
- REST polling remains active while disconnected and during history recovery.
- Added event serialization/publication and frontend state-update tests. Focused frontend tests pass with Node's built-in test runner.

### Phase 3.1 — implemented

- Score snapshots and delivery cursors are merged monotonically; duplicate/out-of-order lifecycle events are buffered and reconciled with REST recovery.
- Events received during initial loading or an active recovery are retained until delivery history is contiguous.
- Reconnect recovery preserves innings completion and terminal match results.
- Focused frontend tests cover loading/recovery races, duplicate/out-of-order events and disconnect/reconnect completion scenarios.

### Phase 4 — implemented; live Gemini verification pending

- Important persisted events (boundaries, wickets, innings completion and match results) trigger concise commentary generation asynchronously after the scoring transaction commits.
- Commentary is stored with its match, delivery sequence, over/ball context, event type and source. A database uniqueness constraint and in-process deduplication prevent duplicate event rows.
- Gemini is an optional backend provider. If disabled, unconfigured or unavailable, verified-data deterministic commentary is stored instead. Generated numeric claims not present in the supplied match context are rejected in favor of fallback text.
- `GET /api/matches/{id}/commentary?limit=20` returns bounded, newest-first commentary. Newly persisted entries are also sent through the existing match WebSocket.
- The frontend shows newest-first commentary, event/delivery context and whether the source was Gemini-assisted or deterministic fallback. REST retrieval recovers entries missed during disconnects.
- H2/provider and frontend merge tests are included. Live calls to Google Gemini and live MySQL deployment have not been verified in this environment.

### Phase 5 — Ask the Match implemented; live Gemini verification pending

- `POST /api/matches/{id}/ask` accepts a validated question and loads the match snapshot, completed innings and latest ten persisted deliveries.
- Answers can explain the current score, wickets, overs, required runs and required run rate. The AI prompt is restricted to the loaded match facts; responses containing unverified numeric claims use a deterministic answer instead.
- Ask the Match reuses the backend Gemini client. If Gemini is disabled or unavailable, a deterministic answer is returned from the same persisted context.
- The React match centre provides suggested questions, loading/error states and a session-local conversation. Conversation history is held in page state only and is not stored in the database.
- Tests cover API behavior, known match context, missing matches, provider failures and frontend conversation state. Live Gemini verification remains pending; MySQL migration verification is recorded in Phase 8.

### Phase 6 — Fan Predictions and Leaderboard implemented

- The demo participant is identified by a browser-local ID and is labelled as a local demo participant; this is not authentication.
- A participant may submit one prediction per match, innings and over, before the first delivery of that over. Open-window responses identify the upcoming over and its closing condition.
- Each prediction guesses the over's total runs (including extras) and whether any wicket will fall. An exact run total awards 10 points and a correct wicket outcome awards 5; points are additive, deterministic, and capped at 15 per prediction.
- Predictions resolve from persisted deliveries after six legal balls or when the innings ends early. Wide/no-ball totals are included, but those deliveries do not count toward the six-ball boundary. A persisted `resolved` guard and row lock prevent repeat scoring.
- Match-scoped leaderboard rows are ordered by points, correct run predictions, correct wicket predictions, then participant ID. Results are published as `PREDICTION_RESOLVED` events over the existing match WebSocket.
- The frontend exposes the prediction window, local participant's submitted/results history and the match leaderboard. It consumes live results and refreshes the REST snapshot during reconnect/fallback polling.
- Startup repairs invalid legacy demo overs/innings metadata and restores a missing current-innings snapshot without deleting delivery history or replacing persisted score fields. Ask the Match's deterministic fallback answers supported score, run-rate, wickets, overs, recent-delivery and result questions.
- Focused backend tests cover deadline/duplicate submission, illegal deliveries, early innings resolution, point totals, ranking, event publication, legacy-state repair, Ask fallback and simulated key-moment commentary. Frontend state tests cover participant persistence and live/recovery result merging.

### Phase 7 — Match Discussion implemented; live server verification pending

- Match-specific discussion messages and replies are persisted in the Flyway V5 `match_discussion_messages` table, scoped to an existing match and linked to the shared local demo participant.
- Messages are limited to 500 characters. Message and reply APIs validate content and match/parent-message scope; discussion remains open after a match completes.
- `GET /api/matches/{id}/discussion?limit=20` returns newest-first bounded pages. `beforeId` pages older messages, while `afterId` recovers newer persisted messages after reconnect. The page includes `hasMore` and `nextCursor`.
- New messages and replies are emitted as `DISCUSSION_MESSAGE` events through the existing match WebSocket only after their persistence transaction commits. The frontend merges by persisted message ID, recovers missed messages using REST and supports loading older messages.
- A non-destructive fresh-demo workflow supports `DEMO_MATCH_ID=demo-<unique-suffix>`; on startup, previous live `demo` runs are archived without deleting their scores, innings or deliveries. The legacy `31.1/20` display came from 187 persisted legal balls exceeding a 20-over format. Such legacy records are retained and archived, and the UI labels the recorded overs rather than silently clamping or rewriting them.
- H2 integration and frontend state tests cover API validation, replies, pagination, completed-match discussion, event payloads and deduplication. Flyway checksums and Hibernate schema validation have since passed against the configured local MySQL database; the GitHub Actions job additionally tests migrations against a new MySQL schema.

### Planned for later phases

- User registration/login, JWT authentication and fan/admin roles.
- Production-grade identity, moderation, rate limiting and broader community controls.

### Phase 8 — Workflow verification

- Added an H2-backed cross-feature test covering prediction submission, scoring, leaderboard results, match completion, discussion and Ask the Match.
- Added a random-port HTTP/WebSocket integration test for committed discussion events.
- Integration tests clear their shared in-memory data in dependency order before each test.
- Added a `mysql-it` profile that runs Flyway validation and Hibernate schema validation against MySQL, and asserts the expected migrated tables and discussion foreign keys.
- Added a Maven Wrapper pinned to Maven 3.9.12 with a checked distribution SHA-256, and set a fixed Maven output timestamp for repeatable JAR packaging.
- Added a GitHub Actions workflow using a fresh MySQL 8.0.45 service, Java 21, Node 22.12.0 and `npm ci`. It runs backend/frontend checks, compares two backend JAR builds byte-for-byte, and uploads the executable API JAR and static frontend bundle.
- Local verification passed at that phase: 62 backend unit/integration tests, one MySQL migration integration test against the configured database, 20 frontend tests, frontend lint/build, and a byte-identical repeat JAR build.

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

The API listens on the hosting platform's `PORT` when present, then `SERVER_PORT`, then port `8080`. The startup runner creates the configured demo match only if it is absent. By default its ID is `demo`; previous active demo runs are archived when a different `DEMO_MATCH_ID` is configured. Flyway applies the schema migrations, then Hibernate validates the schema. The simulator begins after startup and attempts a new delivery every three seconds until the match is complete. REST and WebSocket origins are configured with `CORS_ALLOWED_ORIGINS` and `WEBSOCKET_ALLOWED_ORIGINS`.

To start a fresh demo without deleting existing data, configure a new ID and restart the backend, for example `$env:DEMO_MATCH_ID = 'demo-run-20260601'`. IDs must be `demo` or start with `demo-` and contain only letters, digits, underscores or hyphens. The previous live demo is marked `ARCHIVED`; persisted match, innings and delivery records remain available. Use a different unique suffix for each new run.

Key-event commentary and deterministic fallback are enabled by default. Ask the Match uses deterministic answers unless Gemini is enabled. Set `GEMINI_AI_ENABLED=true` and `GEMINI_API_KEY` in `backend/.env` or the backend process environment to enable Gemini for Ask the Match. Set `AI_COMMENTARY_ENABLED=true` as well if Gemini-generated commentary is wanted. Never put the key in `frontend/.env` or a `VITE_*` variable. `GEMINI_MODEL` may select another supported model. Set `COMMENTARY_GENERATION_ENABLED=false` to suspend automatic commentary generation while retaining the read API.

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

Keep the API and database in the same region and avoid a public MySQL listener. The simulator and WebSocket sessions are currently single-instance/in-memory, so do not scale the API horizontally. This is a demo deployment, not a production-ready public community: authentication, chat moderation and abuse controls are not implemented.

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
5. In browser developer tools, confirm REST requests use HTTPS, the socket connects to `wss://<api-domain>/ws/matches/demo`, and new delivery events arrive. Verify reconnect recovery after a controlled backend restart.
6. Confirm database rows survive a backend restart before inviting users.

No hosting account, domain, or production credentials are available in this workspace, so these deployment smoke checks have not been performed.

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
| `fan_participants` | Local demo participant identifiers and display labels (not authenticated accounts) |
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
| `COMMENTARY_GENERATION_ENABLED` | Backend | Enable after-commit commentary processing and deterministic fallback | `true` |
| `AI_COMMENTARY_ENABLED` | Backend | Allow Gemini-generated event commentary | `false` |
| `GEMINI_AI_ENABLED` | Backend | Allow Gemini answers for Ask the Match | `false` |
| `GEMINI_API_KEY` | Backend | Server-side Gemini API key; never expose through `VITE_*` | Set locally when enabling AI |
| `GEMINI_MODEL` | Backend | Gemini model name used by the provider | `gemini-2.5-flash` |
| `VITE_API_BASE_URL` | Frontend | Central Axios API prefix or absolute deployed API base | `/api` or `https://api.example.com/api` |
| `VITE_BACKEND_URL` | Vite dev server | `/api` proxy target | `http://localhost:8080` |
| `VITE_WEBSOCKET_BASE_URL` | Frontend | Optional WebSocket server origin; HTTPS upgrades to WSS | `https://api.example.com` |

Examples are provided in `backend/.env.example` and `frontend/.env.example`. The backend also accepts process environment variables. Do not put credentials in the Vite environment; `VITE_*` values are exposed to browser code.

## API endpoints currently implemented

| Method | Path | Response |
| --- | --- | --- |
| `GET` | `/api/health` | `200 OK`, `{"status":"ok"}` |
| `GET` | `/api/matches` | Match summaries with score, format, target, result and persisted innings summaries |
| `GET` | `/api/matches/{id}/balls?cursor={seq}&limit={n}` | Bounded page of deliveries after the exclusive cursor, plus `nextCursor` and `hasMore` |
| `GET` | `/api/matches/{id}/balls?since={seq}` | Legacy exclusive sequence filter; page size defaults to 20 |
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
| `WS` | `/ws/matches/{id}` | JSON delivery, lifecycle, commentary, prediction and discussion events after database commit |

Example requests:

```powershell
curl.exe -i http://localhost:8080/api/health
curl.exe -i http://localhost:8080/api/matches
curl.exe -i "http://localhost:8080/api/matches/demo/balls?cursor=0&limit=20"
curl.exe -i "http://localhost:8080/api/matches/demo/commentary?limit=20"
curl.exe -i -X POST http://localhost:8080/api/matches/demo/ask `
  -H "Content-Type: application/json" `
  -d '{"question":"What is the required run rate?"}'
curl.exe -i "http://localhost:8080/api/matches/demo/predictions/open?participantId=local-demo-user-01"
curl.exe -i -X POST http://localhost:8080/api/matches/demo/predictions `
  -H "Content-Type: application/json" `
  -d '{"participantId":"local-demo-user-01","innings":1,"overNumber":0,"predictedRuns":7,"wicketInOver":false}'
curl.exe -i "http://localhost:8080/api/matches/demo/predictions/results?participantId=local-demo-user-01"
curl.exe -i "http://localhost:8080/api/matches/demo/leaderboard?limit=20"
curl.exe -i "http://localhost:8080/api/matches/demo/discussion?limit=20"
curl.exe -i -X POST http://localhost:8080/api/matches/demo/discussion `
  -H "Content-Type: application/json" `
  -d '{"participantId":"local-demo-user-01","content":"Great over!"}'
```

An unknown match returns `404`; invalid match IDs, negative cursors, or limits outside 1–100 return `400`. A known match with no deliveries returns an empty `balls` array and `hasMore: false`.

The Ask request body is `{"question":"What is the required run rate?"}`; its response contains `answer` and `source` (`GEMINI` or `FALLBACK`). Questions must be nonblank and no longer than 500 characters.

## Simulator and scoring

The scheduled simulator produces dot balls, bat runs, wides, no-balls, byes, leg-byes and wickets using rosters consistent with the batting/bowling sides. Simulation and scoring are independent from commentary generation. Database writes for a delivery and its updated match score share one transaction; commentary generation is dispatched after commit so provider latency cannot hold the scoring transaction open.

Overs are represented as legal balls divided into six-ball overs (for example, 14 legal balls is `2.2`). Wides and no-balls do not count as legal balls; byes and leg-byes do. Run rate is `runs * 6 / legalBalls`, rounded to two decimal places, and is `0.00` before a legal ball is bowled. An innings ends at ten wickets or its configured overs limit. The second innings ends when the chasing team reaches its target or its innings limit; a tied result is persisted. The simulator makes no further writes after completion.

Prediction deadlines are checked while holding the same match-row lock used by delivery recording. A submission is accepted only for the next over and before any delivery for that over has been persisted. The server aggregates each over's stored `totalRuns` (including extras) and wickets; the window resolves at six legal deliveries or at the end of an innings. An exact runs prediction awards 10 points and a correct yes/no wicket prediction awards 5. The leaderboard uses points, correct run predictions, correct wicket predictions, and participant ID as stable tie-breaks. The demo participant ID is browser-local and client-supplied; users can clear or spoof it, so it must not be used for real accounts or prizes.

Discussion content is trimmed and capped at 500 characters. Each message may reference a parent in the same match; the database stores parent links and participant attribution. `beforeId` and `afterId` are exclusive message-ID cursors, and page limits are 1–100. The browser shares the same persistent local demo participant ID as Fan Predictions. This is intentionally a local prototype: IDs can be spoofed, there is no moderation or rate limiting, and completed matches continue to accept posts.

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

The profile runs the normal H2 tests and an additional MySQL test that starts Flyway, validates migration checksums, validates JPA mappings, and checks migrated tables/foreign keys. Use an isolated schema so Flyway cannot apply pending migrations to a database containing application data. In CI, a clean MySQL 8.0.45 service is provisioned for this test. The configured local database already contained V1–V5; local Flyway validation and Hibernate schema validation both passed without deleting or rewriting match data.

The backend suite covers scoring/overs/run-rate rules, demo initialization idempotence, delivery sequencing, lifecycle transitions, successful chases, ties, player rotation, bounded cursor pagination, API validation, event payloads, commentary fallback/duplicate handling and ordering, Ask the Match context/provider fallback/API validation, prediction deadlines/submission uniqueness/resolution/points/ranking, legacy demo repair, discussion posting/replies/pagination and frontend state merging. H2 tests disable the scheduled simulator and commentary listener; provider behavior is tested with a local fake and does not call Gemini.

For manual runtime verification, start MySQL and Spring Boot, then run the example `curl.exe` requests above. Observe the frontend connection indicator change to live updates; stop the backend WebSocket endpoint to verify automatic reconnection and REST fallback.

## AI tools usage log

- Copilot assistance was used to inspect and extend the existing project architecture, implement backend/frontend phases and tests, and update the technical documentation.
- Gemini calls are made only by the optional backend provider when explicitly enabled and configured; otherwise event commentary is deterministic and uses persisted match facts.
- Tests and runtime checks that could not be executed in this environment are explicitly identified below.

## Known limitations

- Local verification passed with Java 21.0.13.1+2 and Maven 3.9.12: 62 backend unit/integration tests, one MySQL migration integration test, 20 frontend unit tests and 10 rendered UI tests, lint, production build and byte-identical repeat JAR packaging. The HTTP/WebSocket test uses an embedded server on a random local port.
- MySQL migration checksums and the mapped schema were validated against the existing local database. A fresh-schema migration run is configured in GitHub Actions but remains pending until that workflow executes. Live Gemini provider calls and production deployment have not been verified.
- Phase 10 deployment configuration is prepared but has not been deployed: no hosting account or domain is connected, and the local Docker engine is unavailable for building/running the image. Verify the container and health/WebSocket behavior in the selected host before release.
- The production Dockerfile uses major-version Eclipse Temurin image tags rather than immutable image digests; pin and regularly update approved digests if container-image reproducibility is required.
- The H2 profile uses Hibernate schema creation and disables Flyway; it does not replace the dedicated MySQL migration verification.
- The simulator currently assumes one backend instance. Sequence uniqueness is enforced by MySQL, but coordinated multi-instance scheduling/sequence allocation requires a future distributed lock or database-backed allocator.
- The demo uses a fixed local roster and simplified outcomes; it is not a complete cricket rules engine or production match data feed.
- The current match API does not provide venue metadata, upcoming fixtures or individual player scorecards; the redesigned pages show explicit empty/unavailable states instead of placeholder records.
- WebSockets are unauthenticated and configured for local development origins. Add authentication/authorization and production origin/TLS controls before exposing the endpoint publicly.
- Ask the Match conversation is held only in frontend memory and is lost when the page is reloaded. Gemini answers remain probabilistic; the deterministic fallback and verified score data are authoritative.
- The local participant ID is not a secure identity; prediction ownership and leaderboard entries are suitable only for the local demo. Authentication, rate limits, abuse prevention and prize eligibility controls are not implemented.
- Production authentication, moderation, abuse controls and user-managed identities remain planned.
