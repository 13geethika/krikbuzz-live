# Krikbuzz Live

Krikbuzz Live is a real-time cricket match centre in development. It aims to bring match information, AI-assisted insights and a shared fan experience into one match-day companion. Phases 2 and 2.1 add a persisted demo match, a scheduled ball simulator, match lifecycle rules and bounded history APIs. Phase 3 adds WebSocket score updates with REST recovery and fallback.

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
| Backend | Java 17+, Spring Boot, Spring Web, Spring Data JPA, Bean Validation, Maven |
| Database | MySQL 8+, Flyway schema migrations |
| Backend tests | JUnit, Spring Boot Test, Mockito, H2 test profile |
| Planned integrations | Spring WebSocket, Gemini API, JWT |

## Project structure

```text
krikbuzz-live/
├── frontend/
│   ├── src/
│   │   ├── api/                 # Axios client and API functions
│   │   ├── components/          # Shared layout, match centre and status UI
│   │   ├── hooks/               # Health and polled match state
│   │   └── pages/               # Route-level screens
│   ├── .env.example
│   └── vite.config.js
├── backend/
│   ├── src/main/java/com/krikbuzz/live/
│   │   ├── config/              # Startup initialization
│   │   ├── controller/          # Health, matches and ball history endpoints
│   │   ├── dto/                 # API response DTOs
│   │   ├── entity/              # Match, innings, and ball delivery persistence models
│   │   ├── exception/           # API errors and match-not-found handling
│   │   ├── repository/          # Spring Data JPA repositories
│   │   ├── service/             # Scoring, queries, simulation and initialization
│   │   └── websocket/           # Match-scoped WebSocket event delivery
│   ├── src/main/resources/db/migration/
│   ├── src/test/
│   ├── .env.example
│   └── pom.xml
├── ARCHITECTURE.md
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
- Unit and H2-backed API integration tests are included; live MySQL/runtime verification is limited by the environment (see Known limitations).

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

### Planned for later phases

- User registration/login, JWT authentication and fan/admin roles.
- Predictions, leaderboard and fan chat.
- AI commentary and the Ask the Match assistant.

The demo scoreboard is generated by the backend. The frontend does not contain hardcoded live score values.

## Prerequisites

- Node.js 20.19+ or 22.12+ and npm (Vite 8 requirement).
- JDK 17 or newer.
- Maven 3.6.3 or newer.
- MySQL 8.0+ (or a compatible MySQL server).

Confirm versions:

```powershell
node --version
npm --version
java -version
mvn -version
mysql --version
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
mvn spring-boot:run
```

The API listens on port `8080` by default; set `SERVER_PORT` to override it. The startup runner creates the `demo` match only if it is absent. Flyway applies the schema migrations, then Hibernate validates the schema. The simulator begins after startup and attempts a new delivery every three seconds until the match is complete. WebSocket origins are configured with `WEBSOCKET_ALLOWED_ORIGINS`.

Disable simulation for a local session by setting `SIMULATOR_ENABLED=false`. The API remains available, but this phase does not include an endpoint to manually add deliveries.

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

The MySQL account needs the DDL privileges for Flyway to create the Phase 2 tables. Scope credentials to this local development database and use an appropriately managed account in deployment.

### Database tables

| Table | Purpose |
| --- | --- |
| `cricket_matches` | Match identity, teams, format, lifecycle, current innings score and player rotation state |
| `match_innings` | Persisted score and completion/result state for each innings |
| `ball_deliveries` | Every delivery, including illegal deliveries; each row references a match |

`ball_deliveries` has a database-level unique constraint on `(match_id, sequence_number)`. Sequence numbers advance for every recorded delivery. Over/ball position is based on legal balls; a wide/no-ball repeats the next legal ball position. Flyway migrations live under `backend/src/main/resources/db/migration/`.

## Environment variables

| Variable | Used by | Purpose | Example |
| --- | --- | --- | --- |
| `DB_URL` | Backend | JDBC URL | `jdbc:mysql://localhost:3306/krikbuzz_db` |
| `DB_USERNAME` | Backend | MySQL application username | `krikbuzz_app` |
| `DB_PASSWORD` | Backend | MySQL password | Set locally; never commit |
| `SERVER_PORT` | Backend | Optional HTTP port | `8080` |
| `SIMULATOR_ENABLED` | Backend | Enable/disable scheduled demo simulation | `true` |
| `DEMO_OVERS_LIMIT` | Backend | Configured demo overs per innings (1–50) | `20` |
| `DEMO_INNINGS_LIMIT` | Backend | Demo innings count (1–2) | `2` |
| `WEBSOCKET_ALLOWED_ORIGINS` | Backend | Comma-separated browser origins allowed to connect to WebSockets | `http://localhost:5173,http://127.0.0.1:5173` |
| `VITE_API_BASE_URL` | Frontend | Central Axios API prefix | `/api` |
| `VITE_BACKEND_URL` | Vite dev server | `/api` proxy target | `http://localhost:8080` |
| `VITE_WEBSOCKET_BASE_URL` | Frontend | Optional WebSocket server base; defaults to the current origin | `http://localhost:8080` |

Examples are provided in `backend/.env.example` and `frontend/.env.example`. The backend also accepts process environment variables. Do not put credentials in the Vite environment; `VITE_*` values are exposed to browser code.

## API endpoints currently implemented

| Method | Path | Response |
| --- | --- | --- |
| `GET` | `/api/health` | `200 OK`, `{"status":"ok"}` |
| `GET` | `/api/matches` | Match summaries with score, format, target, result and persisted innings summaries |
| `GET` | `/api/matches/{id}/balls?cursor={seq}&limit={n}` | Bounded page of deliveries after the exclusive cursor, plus `nextCursor` and `hasMore` |
| `GET` | `/api/matches/{id}/balls?since={seq}` | Legacy exclusive sequence filter; page size defaults to 20 |
| `WS` | `/ws/matches/{id}` | JSON delivery, innings-completion and match-completion events after database commit |

Example requests:

```powershell
curl.exe -i http://localhost:8080/api/health
curl.exe -i http://localhost:8080/api/matches
curl.exe -i "http://localhost:8080/api/matches/demo/balls?cursor=0&limit=20"
```

An unknown match returns `404`; invalid match IDs, negative cursors, or limits outside 1–100 return `400`. A known match with no deliveries returns an empty `balls` array and `hasMore: false`.

## Simulator and scoring

The scheduled simulator produces dot balls, bat runs, wides, no-balls, byes, leg-byes and wickets using rosters consistent with the batting/bowling sides. Simulation is independent of AI, WebSockets and browser polling. Database writes for the delivery and its updated match score share one transaction.

Overs are represented as legal balls divided into six-ball overs (for example, 14 legal balls is `2.2`). Wides and no-balls do not count as legal balls; byes and leg-byes do. Run rate is `runs * 6 / legalBalls`, rounded to two decimal places, and is `0.00` before a legal ball is bowled. An innings ends at ten wickets or its configured overs limit. The second innings ends when the chasing team reaches its target or its innings limit; a tied result is persisted. The simulator makes no further writes after completion.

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
mvn test
```

The suite covers scoring/overs/run-rate rules, demo initialization idempotence, delivery sequencing, lifecycle transitions, successful chases, ties, player rotation, bounded cursor pagination, API validation, event payloads and frontend live-state updates. H2 tests disable the scheduled simulator and do not depend on it running continuously.

For manual runtime verification, start MySQL and Spring Boot, then run the example `curl.exe` requests above. Observe the frontend connection indicator change to live updates; stop the backend WebSocket endpoint to verify automatic reconnection and REST fallback.

## AI tools usage log

- Copilot assistance was used to inspect and extend the existing project architecture, implement Phase 2 backend/frontend code and tests, and update the technical documentation.
- The simulator uses deterministic rules with randomized outcomes and contains no AI model/provider integration.
- Tests and runtime checks that could not be executed in this environment are explicitly identified below.

## Known limitations

- The system Java is 8 and Maven is not on PATH. The VS Code Java test runner used JDK 25 and the focused H2 backend tests passed; the Spring Boot launch/build attempt failed, so the MySQL Flyway migration and live REST/WebSocket endpoints could not be verified here. The MySQL 8 Windows service is present and running.
- The simulator currently assumes one backend instance. Sequence uniqueness is enforced by MySQL, but coordinated multi-instance scheduling/sequence allocation requires a future distributed lock or database-backed allocator.
- The demo uses a fixed local roster and simplified outcomes; it is not a complete cricket rules engine or production match data feed.
- WebSockets are unauthenticated and configured for local development origins. Add authentication/authorization and production origin/TLS controls before exposing the endpoint publicly.
- Predictions, leaderboard, chat, authentication and AI features are planned, not implemented.
- Google Fonts are loaded from Google Fonts when network access is available; local system fallbacks are configured.
