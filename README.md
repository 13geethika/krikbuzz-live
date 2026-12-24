# Krikbuzz Live

Krikbuzz Live is a mobile-first cricket match centre with a continuously simulated demo match. It combines a live scorecard, ball-by-ball updates, commentary, match questions, predictions, a leaderboard, and fan discussion.

- **Live app:** https://krikbuzz-inky.vercel.app/
- **API health:** https://krikbuzz-live-production-b9d305b8.up.railway.app/api/health
- **Repository:** https://github.com/13geethika/krikbuzz-live

## Features

- A persisted demo match that rolls into new innings cycles. Deliveries have increasing sequence numbers and are scored using legal-ball and extras rules.
- Live match events over WebSocket, with ordered delivery replay after reconnect.
- Optional Gemini commentary, match Q&A grounded in persisted match data, and optional AI-assisted chat moderation. Deterministic commentary and answers provide fallback when Gemini is disabled, unavailable, or out of quota.
- Run-bucket predictions, over locking, scoring, and a persisted leaderboard.
- Authenticated fan chat and discussion with a per-user limit of five messages per ten seconds.
- Fan and admin roles enforced by the API. The simulate endpoint is admin-only.
- Responsive React UI with loading, empty, error, and route-level fallback states.

## Technology

- **Frontend:** React 19, Vite 8, React Router 7, Axios, CSS
- **Backend:** Java 17+, Spring Boot 3, Spring Security, Spring Data JPA, Bean Validation
- **Data:** MySQL with Flyway migrations
- **Realtime:** Spring WebSocket
- **AI:** Google Gemini API through a server-side Java HTTP client
- **Tests:** JUnit, Spring Boot Test, Mockito, H2, Node test runner, Vitest, Testing Library
- **Hosting:** Vercel static frontend and Railway Spring Boot API

## Local setup

### Prerequisites

Install Java 17 or later, Node.js 22, npm, and MySQL. The Maven wrapper is included.

Create a MySQL database and a local database user with access to it. Copy the example environment files and edit the local values:

```powershell
Copy-Item backend/.env.example backend/.env
Copy-Item frontend/.env.example frontend/.env.local
```

The backend environment file contains the required settings. Replace placeholders with your own local values:

```dotenv
DB_URL=jdbc:mysql://localhost:3306/krikbuzz_db
DB_USERNAME=<local-mysql-user>
DB_PASSWORD=<local-mysql-password>
JWT_SECRET=<random-secret-at-least-32-characters>
GEMINI_API_KEY=<optional-server-side-gemini-key>
```

Set DB_URL, DB_USERNAME, and DB_PASSWORD in backend/.env to match the local database. The example URL uses jdbc:mysql://localhost:3306/krikbuzz_db. Keep populated environment files out of Git.

Start the API from the backend directory:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Flyway applies database migrations at startup. The base profile uses MySQL and the API listens on port 8080 unless PORT or SERVER_PORT is set.

Start the frontend in a second terminal:

```powershell
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173. The Vite development server proxies /api and /ws to VITE_BACKEND_URL, which defaults to http://localhost:8080.

### Checks

```powershell
cd backend
.\mvnw.cmd test
```

```powershell
cd frontend
npm run lint
npm test
npm run build
```

The optional mysql-it Maven profile runs migration checks against a MySQL test database. Set DB_URL, DB_USERNAME, and DB_PASSWORD environment variables before running it.

## Environment variables

Use the example files as templates. Values below are names and safe examples only. Never put real credentials in Git or in frontend variables.

### Backend

| Variable | Purpose |
| --- | --- |
| DB_URL | MySQL JDBC URL, for example jdbc:mysql://localhost:3306/krikbuzz_db |
| DB_USERNAME, DB_PASSWORD | Application database account |
| DB_MIGRATION_USERNAME, DB_MIGRATION_PASSWORD | Optional separate Flyway account. Defaults to the application account |
| PORT, SERVER_PORT | HTTP port. The host-provided PORT takes precedence |
| SPRING_PROFILES_ACTIVE | Set to prod for production settings. The Docker image selects this profile |
| CORS_ALLOWED_ORIGINS | Comma-separated browser origins allowed for REST |
| WEBSOCKET_ALLOWED_ORIGINS | Comma-separated browser origins allowed for WebSocket handshakes |
| SIMULATOR_ENABLED | Enables the demo delivery simulator. Defaults to true |
| DEMO_MATCH_ID, DEMO_OVERS_LIMIT, DEMO_INNINGS_LIMIT | Demo match ID and format |
| JWT_SECRET, JWT_EXPIRATION_SECONDS | JWT signing secret and token lifetime |
| ADMIN_EMAIL, ADMIN_PASSWORD, ADMIN_NAME | Optional startup admin account bootstrap |
| COMMENTARY_GENERATION_ENABLED | Enables the asynchronous commentary listener. Defaults to true |
| AI_COMMENTARY_ENABLED, GEMINI_AI_ENABLED, AI_MODERATION_ENABLED | Feature switches for Gemini commentary, Ask, and moderation. Defaults to false |
| GEMINI_API_KEY, GEMINI_MODEL | Server-only Gemini credentials and model. Default model is gemini-3.5-flash-lite |
| AI_COMMENTARY_MAX_PER_MINUTE, AI_COMMENTARY_MIN_INTERVAL_SECONDS | Commentary request cap and spacing |

### Frontend

| Variable | Purpose |
| --- | --- |
| VITE_API_BASE_URL | API base URL, such as /api locally or https://api.example.com/api when separately hosted |
| VITE_BACKEND_URL | Vite development proxy target. Defaults to http://localhost:8080 |
| VITE_WEBSOCKET_BASE_URL | Optional WebSocket backend origin. HTTPS is upgraded to WSS |

Vite variables are included in the browser build. Do not place passwords, signing keys, or Gemini keys in any VITE_* variable.

## API reference

All match routes below use demo as the example match ID. Protected requests use Authorization: Bearer <token>.

| Method and path | Access | Purpose |
| --- | --- | --- |
| GET /api/health | Public | Health response |
| POST /api/auth/signup | Public | Create a fan account from email, password, and name |
| POST /api/auth/login | Public | Return a bearer token and user |
| GET /api/auth/me | Authenticated | Return the current user |
| GET /api/matches | Public | List matches and current score state |
| GET /api/matches/{id}/balls?since={seq} | Public | Return later deliveries in sequence order. Also accepts cursor and limit |
| GET /api/matches/{id}/commentary?limit=20 | Public | Recent persisted commentary |
| POST /api/matches/{id}/ask | Authenticated | Ask a question with a question field |
| GET /api/matches/{id}/predictions/open | Public | Current prediction window |
| POST /api/matches/{id}/predictions | Authenticated | Submit innings, over, and a 0-5, 6-10, or 11+ bucket |
| GET /api/matches/{id}/predictions/results | Authenticated | Current user's prediction results |
| GET /api/matches/{id}/leaderboard | Public | Match leaderboard |
| POST /api/matches/{id}/chat | Authenticated | Post a text message |
| GET /api/matches/{id}/discussion | Public | Read paginated discussion |
| POST /api/matches/{id}/discussion | Authenticated | Post a content message |
| POST /api/matches/{id}/discussion/{messageId}/replies | Authenticated | Reply using a content field |
| POST /api/matches/{id}/simulate | Admin | Simulate a delivery manually |

Chat and discussion posts are limited to 500 characters. Abusive content returns HTTP 422. Exceeding the message limit returns HTTP 429 with Retry-After.

Prediction buckets are 0-5, 6-10, and 11+ runs. An exact bucket earns 10 points and an adjacent bucket earns 3 points.

### WebSocket

Connect to /ws?matchId=demo&since=123. The server replays later ball events in sequence order, then sends live events. Ball messages include type: ball and an increasing seq. Other event types include score/lifecycle updates, commentary, prediction results, and discussion messages.

## Runtime notes

The simulator, WebSocket subscriptions, and chat limiter are process-local. Run one backend replica. Multi-replica fan-out and shared rate limiting are not implemented.

Gemini is optional and disabled by default. When enabled, the commentary provider defaults to at most 8 requests per minute with an 8-second minimum interval, while the simulator emits a delivery every 3 seconds (about 20 per minute). Some deliveries therefore receive deterministic fallback commentary even when Gemini is enabled; provider quota exhaustion also triggers fallback. Ask the Match uses verified match data or returns an unavailable response when Gemini cannot answer. The application remains functional with Gemini disabled.
