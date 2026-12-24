# Krikbuzz Live

A real-time cricket match centre with live scores, over predictions, AI commentary, match Q&A, and moderated fan chat.

- **Live app:** https://krikbuzz-inky.vercel.app
- **API health:** https://krikbuzz-live-production-b9d305b8.up.railway.app/api/health
- **Repo:** https://github.com/13geethika/krikbuzz-live

## Test accounts

- **Fan:** Create an account through the app.
- **Admin:** gopi@gmail.com / Gopi@1234
  Use this account to verify the admin-only match simulation control.

## Tech Stack

- **Frontend:** React 19, Vite, React Router, Axios (hosted on Vercel)
- **Backend:** Java 17+, Spring Boot 3, Spring Security (JWT), WebSockets (hosted on Railway)
- **Database:** MySQL 8 with Flyway migrations (H2 for tests)
- **AI:** Google Gemini API (server-side only) with safe fallback text

## Quick Local Setup

You need Java 17+, Node.js 22+, and MySQL.

1. **Copy env files**
   ```powershell
   Copy-Item backend/.env.example backend/.env
   Copy-Item frontend/.env.example frontend/.env.local
   ```
   Fill in `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` (32+ chars) in `backend/.env`. `GEMINI_API_KEY` is optional.

2. **Start backend** (runs Flyway migrations and seeds IPL matches on port `8080`)
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```

3. **Start frontend** (runs on `http://localhost:5173`)
   ```powershell
   cd frontend
   npm ci
   npm run dev
   ```

## Test Logins

- **Fan account:** Click **Get started** on the landing page, then create a new account on `/signup`.
- **Admin account:** Set `ADMIN_EMAIL`, `ADMIN_PASSWORD`, and `ADMIN_NAME` in backend env vars to create an admin on startup. Only admins can call `POST /api/matches/{id}/simulate`.

## Feature Status

| Requirement | Status |
| --- | --- |
| **M1** Auth & roles (`fan`, `admin`) | Done — BCrypt + JWT auth, server-side role checks |
| **M2** Live scoreboard & simulator | Done — `demo` match (MI vs CSK) bowls every 3s and loops |
| **M3** WebSocket live feed & replay | Done — `/ws?matchId=demo&since=<seq>` replays missed balls in order |
| **M4** Predictions & leaderboard | Done — `0-5`, `6-10`, `11+` buckets; 10 pts exact, 3 pts adjacent |
| **M5** Fan chat | Done — realtime, 5 msgs / 10s limit (`429`), abuse filter (`422`) |
| **M6** AI commentary & Ask the Match | Done — grounded in DB data; safe fallback when Gemini hits quota |
| **M7** Product quality | Done — responsive mobile & desktop UI, validation, error states |

## Key Endpoints

| Endpoint | Access | Purpose |
| --- | --- | --- |
| `GET /api/health` | Public | Health check |
| `POST /api/auth/signup`, `/login` | Public | Register or log in (returns JWT) |
| `GET /api/auth/me` | Signed in | Current user profile |
| `GET /api/matches` | Public | Live, upcoming, and completed IPL matches |
| `GET /api/matches/{id}/balls?since={seq}` | Public | Balls after `seq` |
| `WS /ws?matchId={id}&since={seq}` | Public | Replay missed balls, then live stream |
| `POST /api/matches/{id}/predictions` | Signed in | Predict next over (`0-5`, `6-10`, `11+`) |
| `GET /api/matches/{id}/leaderboard` | Public | Match prediction rankings |
| `POST /api/matches/{id}/chat` | Signed in | Send fan chat message |
| `POST /api/matches/{id}/ask` | Signed in | Ask AI about the current match |
| `POST /api/matches/{id}/simulate` | Admin | Manually bowl the next delivery |

## Run Tests

```powershell
# Backend
cd backend
.\mvnw.cmd test

# Frontend
cd frontend
npm run lint
npm test
npm run build
```

## AI Usage Log

- **In the app:** Google Gemini (`gemini-3.5-flash-lite`) generates one-line ball commentary, answers match questions from stored DB facts only, and checks chat messages for abuse. A guard rejects any unverified numbers, and simple built-in fallbacks take over if Gemini is disabled or rate-limited.
- **During development:** Used AI assistance for code reviews, refactoring into modular folders, writing unit/integration tests, and drafting docs. All logic was checked and verified with tests.
