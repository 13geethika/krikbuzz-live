# Architecture

Krikbuzz Live is a React single-page application backed by a Spring Boot REST and WebSocket service. MySQL stores match state and fan activity. The demo simulator produces match deliveries in the backend.

## System overview

```mermaid
flowchart LR
    Fan[Fan browser]

    subgraph Vercel
        UI[React and Vite app]
    end

    subgraph Railway[Railway - one Spring Boot replica]
        REST[REST API]
        Auth[JWT authentication and role checks]
        Match[Match, prediction, chat and discussion services]
        Simulator[Demo match simulator]
        AI[AI services and fallback logic]
        WS[WebSocket hub]
    end

    DB[(MySQL)]
    Gemini[Google Gemini API - optional]

    Fan --> UI
    UI -->|HTTPS REST| REST
    UI <-->|WSS - live events and replay| WS
    REST --> Auth
    REST --> Match
    Simulator --> Match
    Match -->|Persist match state and activity| DB
    Match -->|After-commit event| WS
    Match -->|Load verified match context| AI
    AI -->|Persist commentary| DB
    AI -.->|Server-side generation request| Gemini
```

The browser receives a static Vite build from Vercel. API and WebSocket traffic go directly to the Railway service. The API connects to the configured MySQL instance using environment variables. The backend Docker image uses Java 21, runs as a non-root user, selects the prod Spring profile, and listens on the platform-provided PORT.

## Responsibilities

### Frontend

The React application is organized around feature modules: home, matches, live-score, commentary, ask-match, predictions, discussions, and auth. The app router owns route registration and the shared shell. Feature modules own their pages, panels, hooks, and styles. Routes and match panels use lazy loading, loading fallbacks, and error boundaries.

A shared Axios client attaches a stored bearer token to API calls. The live-score hook loads the match snapshot and paginated ball history, merges events by sequence, reconnects to the WebSocket, and requests missing history through REST. The Vercel rewrite and frontend/public/_redirects serve the SPA entry point for client routes.

### Backend

The backend is organized as a modular monolith under `com.krikbuzz.live`, mirroring the frontend's structure:

- `config/` — Spring configuration (`SecurityConfig`, `ApiCorsConfig`, `WebSocketConfig`, `CommentaryAsyncConfiguration`) and startup initializers (`DemoMatchInitializer`, `SampleMatchesInitializer`, `AdminUserInitializer`).
- `common/` — shared API error DTO (`ApiErrorResponse`) and global exception handler (`ApiExceptionHandler`).
- `modules/` — feature modules (`auth`, `health`, `matches`, `commentary`, `askmatch`, `predictions`, `discussions`, `ai`), each owning its `controller`, `service`, `repository`, `entity`, `dto`, `exception`, `security`, or `websocket` classes as needed.

Spring MVC controllers expose the REST API. Services handle authentication, match initialization, simulation, scoring, prediction resolution, moderation, discussion, commentary, and Ask the Match. Repositories use Spring Data JPA for persistence. Request/response records define HTTP and event payloads.

The simulator runs at a three-second fixed rate. It calls the match simulation and scoring services. The persisted demo match retains its sequence and history across restarts. Completed demo cycles are followed by new cycles under the same configured match ID.

### Database

Flyway owns schema creation and versioned changes. Hibernate validates the mapped schema at startup and does not create or update production tables. The schema stores:

- Match state, innings, and sequenced ball deliveries
- Users and fan participants
- Predictions and leaderboard entries
- Commentary and discussion messages

Migrations are in backend/src/main/resources/db/migration. The local test profile uses H2. Production configuration expects MySQL.

## REST and WebSocket flow

1. The frontend fetches GET /api/matches and GET /api/matches/{id}/balls for a snapshot and recent history.
2. It opens /ws?matchId={id}&since={lastSeq}. The handler replays persisted deliveries after the cursor in order, buffers deliveries arriving during replay, and then continues with live events.
3. A delivery is scored and stored in a database transaction. An after-commit listener broadcasts the resulting event to connected match subscribers. The frontend deduplicates and orders events by sequence.
4. On disconnect, the client reconnects with its last sequence. REST history also provides recovery if the socket is unavailable.
5. Commentary, prediction-resolution, and discussion events use the same match event stream.

The WebSocket endpoint accepts match subscriptions without a bearer token and validates the requested match ID. REST CORS and WebSocket origin allowlists are configured separately.

## Authentication and access

Spring Security is stateless. Signup creates a fan account. Passwords are stored as BCrypt hashes. Login returns a signed HS256 JWT, and the frontend sends it as a bearer token. GET /api/auth/me returns the authenticated user.

Match list, ball history, commentary, leaderboard, open prediction window, and discussion reads are public. Prediction submission/results, Ask the Match, chat and discussion writes require authentication. POST /api/matches/{id}/simulate requires the admin role. The optional ADMIN_EMAIL, ADMIN_PASSWORD, and ADMIN_NAME settings bootstrap an admin account at startup. JWT signing uses JWT_SECRET.

REST CORS origins and WebSocket handshake origins are set by CORS_ALLOWED_ORIGINS and WEBSOCKET_ALLOWED_ORIGINS. The API does not use browser sessions.

## AI integrations

Gemini calls are made by the backend using GEMINI_API_KEY; the key is not part of the frontend build. Ask the Match loads persisted score, innings, batter, and delivery facts before building a prompt. Unsupported questions receive an unavailable response. Generated answers containing numeric values absent from the verified facts are rejected in favor of a deterministic answer.

Delivery events trigger commentary generation asynchronously after the scoring transaction commits. Gemini receives delivery context and is constrained to that data. A content guard rejects generated numeric claims that cannot be verified. Generated commentary is persisted with its source and can be sent through the match event stream. Gemini commentary is disabled by default. When enabled, the provider defaults to at most 8 requests per minute with an 8-second minimum interval, while the simulator emits a delivery every 3 seconds (about 20 per minute). Some deliveries therefore receive deterministic fallback commentary even when Gemini is enabled; provider quota exhaustion also triggers fallback. The simulator and scoreboard do not wait for AI generation.

Chat moderation always applies the local text filter and per-user five-messages-per-ten-seconds limiter. Gemini moderation is optional and supplements the local filter. If the provider is unavailable, the local filter remains in use.

## Deployment constraints

The deployed frontend is hosted on Vercel and the backend on Railway. Both point at the public demo match. The backend runs as one replica because simulator scheduling, sequence allocation, WebSocket sessions, and chat rate-limit counters are local to the process. Scaling across replicas requires coordination and shared event delivery, which are not implemented here.

The backend Docker image applies Flyway migrations and validates the schema at startup. Configure database access, allowed frontend origins, JWT settings, and any desired AI flags in the Railway service environment. Configure the API and WebSocket origins in Vercel's build environment. Keep all credentials server-side.
