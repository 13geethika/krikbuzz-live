# Krikbuzz Live

Krikbuzz Live is a real-time cricket match centre in development. It aims to bring match information, AI-assisted insights and a shared fan experience into one match-day companion. This repository establishes the Phase 1 foundation only; it does not yet provide match data or the planned fan features.

## Problem statement

Cricket fans often follow scores, context and community across separate experiences. Krikbuzz Live is intended to bring those parts of the match-day experience closer together, with an incremental, dependable full-stack foundation.

## Project objectives

- Keep the React client and Spring Boot API independently structured.
- Establish a responsive product introduction and a reusable frontend layout.
- Provide a small, testable REST API foundation and a live client-to-server health check.
- Configure MySQL through environment variables without committing secrets.
- Record implementation status honestly and expand the product in later phases.

## Technology stack

| Area | Technologies |
| --- | --- |
| Frontend | React, Vite, JavaScript, React Router, Axios, CSS |
| Backend | Java 17+, Spring Boot, Spring Web, Spring Data JPA, Bean Validation, Maven |
| Database | MySQL |
| Planned integrations | Spring WebSocket, Gemini API, JWT |

## Project structure

```text
krikbuzz-live/
├── frontend/
│   ├── src/
│   │   ├── api/                 # Axios client and API functions
│   │   ├── components/          # Shared application shell and status UI
│   │   ├── hooks/               # Reusable client-side state
│   │   └── pages/               # Route-level screens
│   ├── .env.example
│   └── vite.config.js
├── backend/
│   ├── src/main/java/com/krikbuzz/live/
│   │   ├── config/
│   │   ├── controller/
│   │   ├── dto/
│   │   ├── entity/
│   │   ├── exception/
│   │   ├── repository/
│   │   └── service/
│   ├── src/main/resources/application.properties
│   ├── src/test/
│   ├── .env.example
│   └── pom.xml
├── ARCHITECTURE.md
└── .gitignore
```

## Features and implementation status

### Completed in Phase 1

- React/Vite application, React Router routes, shared header/footer and responsive landing page.
- Centralized Axios client and configurable Vite development proxy.
- Landing-page health connection panel with checking, connected, unavailable, error detail and retry states.
- Spring Boot REST application with a controller/service split and `GET /api/health`.
- MySQL connection properties supplied through `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`.
- Root ignore rules, safe environment examples, and this setup/architecture documentation.

### In progress / verification pending

- Frontend build and lint checks can run where npm dependencies can be installed.
- Backend build, endpoint runtime, and live MySQL connectivity require Java 17+, Maven, and a running MySQL server. Those are not installed in the current development environment; see [Known limitations](#known-limitations).

### Planned for later phases

- User registration/login, JWT authentication and fan/admin roles.
- Cricket match and ball-event models, ball simulation, live scoreboard and WebSocket updates.
- Predictions, leaderboard, fan chat, AI commentary and the Ask the Match assistant.

The landing page describes future work as planned; it does not simulate or claim these features are available.

## Prerequisites

- Node.js 20.19+ or 22.12+ (Vite 8 requirement) and npm.
- JDK 17 or newer.
- Maven 3.6.3 or newer.
- MySQL 8.0+ (or a compatible MySQL server).

Confirm versions before starting:

```powershell
node --version
npm --version
java -version
mvn -version
mysql --version
```

## Installation instructions

From the project root, install the frontend dependencies:

```powershell
Set-Location frontend
npm install
Set-Location ..
```

Create the database as described in [MySQL database configuration](#mysql-database-configuration). Copy the environment examples to local environment files if desired; `.env` files are ignored by Git. Vite reads the frontend `.env` file automatically. Spring Boot reads process environment variables, not `.env` files automatically; export the backend values in the shell before launching Maven.

## Frontend setup and execution

From the root:

```powershell
Copy-Item frontend\.env.example frontend\.env
Set-Location frontend
npm run dev
```

Open the Vite URL printed in the terminal (normally `http://localhost:5173`). The Vite proxy forwards `/api` requests to `http://localhost:8080` by default. Change `VITE_BACKEND_URL` in `frontend/.env` to point the proxy at a different backend host. `VITE_API_BASE_URL` is the centralized client API prefix and should normally remain `/api`.

Build and lint the client:

```powershell
npm run build
npm run lint
```

## Backend setup and execution

Set the environment for the current PowerShell session, then run the API from the backend directory:

```powershell
$env:DB_URL = 'jdbc:mysql://localhost:3306/krikbuzz_db'
$env:DB_USERNAME = 'krikbuzz_app'
$env:DB_PASSWORD = 'replace-with-your-local-password'
Set-Location backend
mvn spring-boot:run
```

The API listens on port `8080` by default. Set `SERVER_PORT` to override it. The Maven test suite can be run from `backend`:

```powershell
mvn test
```

The health controller test is a web-layer test and does not require a live MySQL server.

## MySQL database configuration

Create the initial database from a MySQL client:

```sql
CREATE DATABASE krikbuzz_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
```

For local development, create a dedicated account rather than using the MySQL root account:

```sql
CREATE USER 'krikbuzz_app'@'localhost' IDENTIFIED BY 'replace-with-a-local-password';
GRANT SELECT, INSERT, UPDATE, DELETE ON krikbuzz_db.* TO 'krikbuzz_app'@'localhost';
```

No application tables are introduced in Phase 1. Hibernate is set to `validate`, so the backend will not create or alter schema objects automatically. The application still requires a reachable MySQL database and valid credentials at startup because the datasource is configured as a required dependency.

## Environment variables

| Variable | Used by | Purpose | Example |
| --- | --- | --- | --- |
| `DB_URL` | Backend | JDBC URL of the MySQL database | `jdbc:mysql://localhost:3306/krikbuzz_db` |
| `DB_USERNAME` | Backend | MySQL application username | `krikbuzz_app` |
| `DB_PASSWORD` | Backend | MySQL application password | Set locally; never commit |
| `SERVER_PORT` | Backend | Optional HTTP port | `8080` |
| `VITE_API_BASE_URL` | Frontend | Central Axios API prefix | `/api` |
| `VITE_BACKEND_URL` | Vite dev server | Proxy target for `/api` | `http://localhost:8080` |

Examples are provided in `backend/.env.example` and `frontend/.env.example`. The backend example documents names and values only; Spring Boot does not load it automatically. Never add real credentials or API keys to either example.

## API endpoints currently implemented

| Method | Path | Response |
| --- | --- | --- |
| `GET` | `/api/health` | `200 OK`, JSON `{"status":"ok"}` |

## Testing instructions

Frontend:

```powershell
Set-Location frontend
npm run lint
npm run build
```

Backend (JDK 17+, Maven):

```powershell
Set-Location backend
mvn test
```

Once MySQL and the backend are running, verify the endpoint from PowerShell:

```powershell
curl.exe -i http://localhost:8080/api/health
```

The expected body is `{"status":"ok"}` and the HTTP status is `200`. Open the frontend with the Vite proxy enabled to verify the loading state followed by a connected or unavailable state. Stop the backend and use **Try again** to exercise retry/error handling.

## AI tools usage log

- Copilot assistance was used to scaffold and implement the Phase 1 frontend/backend foundation, prepare project documentation, and review setup and verification steps.
- No external AI API or generated match data is included in the running application.
- Runtime/build checks that could not be executed in this environment are explicitly listed below rather than reported as passing.

## Known limitations

- The current environment has Node.js 24 but Java 8, no Maven executable and no MySQL CLI/server available. Frontend and backend/MySQL end-to-end verification is therefore not complete here.
- A live MySQL server and JDK 17+ are required before the backend can start; the health endpoint is not a database diagnostic and does not verify the connection itself.
- Authentication, match data, live scoring, WebSockets, fan features and AI integrations are future work and are not implemented.
- Google Fonts are loaded from Google Fonts when network access is available; local system fallbacks are configured.
