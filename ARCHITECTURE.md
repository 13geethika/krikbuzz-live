# Architecture

Krikbuzz Live is a React web app connected to a Spring Boot backend and a MySQL database.

## How It Connects

```mermaid
flowchart LR
    Fan[Fan Browser] --> UI[React App on Vercel]
    UI -->|REST API| API[Spring Boot API on Railway]
    UI <-->|WebSocket /ws| API
    Sim[3s Ball Simulator] --> API
    API --> DB[(MySQL)]
    API -.->|Optional| AI[Google Gemini API]
```

## Folder Structure

- **Frontend (`frontend/src/`)**
  - `app/` — routes, layout shell, error boundaries
  - `components/` — reusable buttons, cards, badges, header
  - `modules/` — `home`, `auth`, `matches`, `live-score`, `commentary`, `ask-match`, `predictions`, `discussions`
- **Backend (`backend/src/main/java/com/krikbuzz/live/`)**
  - `config/` — CORS, security, WebSocket, and startup seeders (`DemoMatchInitializer`, `SampleMatchesInitializer`, `AdminUserInitializer`)
  - `common/` — shared error format and exception handler
  - `modules/` — `auth`, `health`, `matches`, `commentary`, `askmatch`, `predictions`, `discussions`, `ai`

## Data Model

Flyway migrations (`backend/src/main/resources/db/migration/`) create and update all tables:

- `cricket_matches` — match details, IPL teams, status (`UPCOMING`, `LIVE`, `COMPLETED`), score, and `last_delivery_seq`
- `match_innings` — score, wickets, overs, and result per cycle and innings
- `ball_deliveries` — every ball with a unique increasing `sequence_number`
- `app_users` — accounts with BCrypt password hash and role (`FAN` or `ADMIN`)
- `fan_participants` — display name and stats link for predictions/chat
- `match_predictions` & `match_leaderboard_entries` — fan picks, points, and rankings
- `match_commentary` — saved ball commentary (`AI` or fallback)
- `match_discussion_messages` — fan chat and replies

## How Reconnect Replay Works

1. Every bowled ball gets the next sequence number (`seq`) and is saved in MySQL.
2. When a fan opens or reconnects to `/ws?matchId=demo&since=100`, the server sends every saved ball after `100` in order.
3. Any new balls bowled during replay are buffered and sent right after, so no ball is missed or out of order.

## How AI Stays Honest

1. Before calling Gemini, the backend reads real numbers (runs, wickets, top scorer from bat runs) from MySQL.
2. Gemini is told to use only those facts.
3. A guardrail checks every number in Gemini's reply. If any number is not in the DB facts, the reply is rejected and a safe built-in answer is returned.
4. Commentary runs in the background so it never slows down the live score.

## Key Trade-offs

- **One backend instance:** The 3-second simulator, WebSocket sessions, and 5-per-10s chat rate limiter live in memory. To scale to **100,000 fans**, the first bottleneck would be single-node WebSocket connections and DB writes; the next step is Redis pub/sub for WebSocket fan-out and shared rate limiting across multiple instances.
- **Gemini Free Tier limits:** The simulator bowls 20 balls/minute, while the Free Tier allows fewer requests. Commentary is capped (default 8/min) and falls back cleanly when limited so the live match never stops.
- **Seeded IPL matches:** `demo` runs live forever (`MI vs CSK`), while `SampleMatchesInitializer` adds 2 completed (`RCB vs KKR`, `SRH vs RR`) and 2 upcoming (`DC vs LSG`, `GT vs PBKS`) matches automatically on startup.
