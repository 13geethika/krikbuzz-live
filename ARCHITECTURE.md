# Krikbuzz Live Architecture

## 1. Project architecture overview

Phase 1 is a small monorepo with a React single-page application and a separately runnable Spring Boot REST API. The browser talks to a centralized Axios client. In local development, Vite proxies `/api` requests to Spring Boot; the frontend does not contain a second hard-coded API host.

The API currently has one health endpoint. The MySQL datasource is configured for the application, but this phase defines no domain entities, repositories, or database schema. Security, match workflows, real-time communication and AI features are future-phase work.

## 2. High-level architecture

```mermaid
flowchart LR
    Browser[Browser]
    React[React app\nReact Router + pages/components]
    Axios[Central Axios client]
    Vite[Vite dev server\n/api proxy]
    API[Spring Boot API]
    Controller[HealthController]
    Service[HealthService]
    DB[(MySQL\nkrikbuzz_db)]

    Browser --> React
    React --> Axios
    Axios --> Vite
    Vite -->|GET /api/health| API
    API --> Controller
    Controller --> Service
    API -. datasource configured\nno Phase 1 entities .-> DB
```

The dashed database edge indicates configured connectivity, not an implemented data access flow: Phase 1 has no repository/entity or endpoint that reads or writes application data.

## 3. Frontend architecture

- `src/main.jsx` mounts the application under `BrowserRouter`.
- `src/App.jsx` defines routes and wraps them in the shared application layout.
- `src/components/` contains the responsive site header/footer and health status presentation.
- `src/pages/` contains route-level page components (landing and not-found).
- `src/api/client.js` creates the shared Axios instance and sets the API base URL and timeout.
- `src/api/health.js` owns the health endpoint call.
- `src/hooks/useBackendHealth.js` owns initial loading, request cancellation, online/offline/error state and retry behavior.
- `src/styles.css` contains shared responsive styles and reduced-motion handling.

The landing page clearly identifies planned experiences and does not present mock match events or unfinished product functionality as live.

## 4. Backend architecture

The Spring Boot application uses constructor injection and a simple controller/service split:

1. `HealthController` maps `GET /api/health`.
2. `HealthService` creates the response data.
3. `HealthResponse` is the response DTO serialized as JSON.

Spring Data JPA and the MySQL JDBC driver are included for the project foundation. No entity or repository is created until a real domain feature requires one. `spring.jpa.hibernate.ddl-auto=validate` prevents automatic schema creation or mutation.

## 5. API communication flow

1. The landing page mounts and the `useBackendHealth` hook issues `GET /health` through the shared Axios instance.
2. The configured API prefix (default `/api`) yields `/api/health`.
3. Vite forwards the request to the configured backend target (default `http://localhost:8080`).
4. Spring maps the request to `HealthController`, which delegates to `HealthService`.
5. The response is `200 OK` with `{"status":"ok"}`.
6. Axios/network/timeout failures are surfaced to the visitor with an unavailable state and a retry action.

Production deployment routing is intentionally not prescribed in Phase 1; Vite's proxy is for local development.

## 6. Database configuration

The datasource reads `DB_URL`, `DB_USERNAME` and `DB_PASSWORD` from the process environment. No credentials are committed. `backend/.env.example` documents the variables but is not automatically loaded by Spring Boot. The operator must create `krikbuzz_db` and export environment values before running the API.

The configured datasource is required at startup. There are no Phase 1 tables or data access operations. Hibernate schema mode is `validate`; future schema management should use reviewed migrations rather than automatic production DDL.

## 7. Technology choices and reasons

- **React and Vite:** lightweight component-based UI with fast development feedback.
- **React Router:** explicit client-side route boundary for additional pages.
- **Axios:** centralized API base URL, timeout and request cancellation support.
- **Spring Boot Web:** conventional Java REST API foundation.
- **Spring Data JPA and MySQL driver:** prepare for future persistence without inventing match-domain tables prematurely.
- **Bean Validation:** available for DTO/input validation when write endpoints are introduced.
- **Maven:** standard dependency and build lifecycle for Java.
- **CSS:** responsive product styling without adding a component framework.

## 8. Folder and package responsibilities

### Frontend

| Location | Responsibility |
| --- | --- |
| `frontend/src/api/` | Shared HTTP client and endpoint functions |
| `frontend/src/components/` | Shared layout and reusable presentation |
| `frontend/src/hooks/` | Reusable stateful client behavior |
| `frontend/src/pages/` | Route content |

### Backend

| Package | Responsibility |
| --- | --- |
| `config` | Cross-cutting Spring configuration, when needed |
| `controller` | HTTP routing and transport concerns |
| `service` | Application behavior and orchestration |
| `repository` | Persistence access abstractions, when domain data exists |
| `entity` | Persistence/domain models, when defined |
| `dto` | API request/response representations |
| `exception` | Centralized API error mapping, when error-producing workflows exist |

Empty packages are reserved, not evidence that corresponding features have been implemented.

## 9. Error-handling approach

The health endpoint has no user input or domain failure cases in this phase. Spring's normal HTTP error behavior remains in place; a broad exception handler is intentionally not introduced without an API error contract to implement. On the client, non-2xx HTTP responses, timeouts, network failures and unexpected health payloads produce a visible error message. Requests are cancelled when the page unmounts, and users may retry after a failure.

## 10. Security considerations

- Secrets are read from environment variables, not committed configuration.
- Environment files, build output, dependencies, logs and common IDE files are excluded in the root `.gitignore`.
- The frontend proxy avoids requiring a permissive CORS policy for local development.
- Spring Security, authentication, authorization, JWT, rate limiting, production TLS/reverse-proxy configuration and API abuse controls are not part of Phase 1.
- Production deployment must use a least-privilege database identity, secret management, HTTPS and explicit origin/security configuration.

## 11. Future WebSocket architecture (planned)

When live match updates are introduced, validated match events should be published by backend application services and broadcast through a dedicated Spring WebSocket/STOMP layer. Clients should subscribe only to authorized match topics, and the REST API should remain responsible for initial snapshots and recovery after disconnects. Authentication, authorization, event ordering, reconnect/backoff and horizontal scaling (for example, a message broker) must be designed before production rollout. No WebSocket endpoint exists in Phase 1.

## 12. Future ball simulation architecture (planned)

Ball simulation should be deterministic and domain-driven: a validated delivery command enters a match/innings service, domain rules compute the resulting ball and score state, and a transaction persists the event and updated snapshot. The same event can then be published for clients. Rules, extras, wickets, innings transitions, idempotency and replay should be covered by domain tests. No simulator or match model exists in Phase 1.

## 13. Future AI integration approach (planned)

AI features should be isolated behind backend services that prepare bounded, verified match context and call a provider adapter (such as Gemini) using server-side credentials. Provider keys must never be exposed to the browser. Requests need timeouts, quotas, safety controls, observability and graceful non-AI fallbacks; generated commentary or advice should be clearly identified and must not be treated as authoritative match data. No AI integration exists in Phase 1.

## 14. Architectural decisions and trade-offs

- **Separate frontend/backend builds:** keeps UI and API responsibilities clear and allows independent deployment; it introduces separate toolchains and local process setup.
- **Vite proxy for local API calls:** keeps browser requests same-origin in development; production routing remains deployment-specific.
- **Required MySQL configuration:** prevents a running backend from implying that persistence is configured when it is not. It means the health route also requires valid database setup to start the application, even though the route does not query the database.
- **No domain schema yet:** avoids speculative cricket modeling before the match and ball-event phase.
- **No security dependency yet:** security remains an explicit later phase as requested; production exposure is not appropriate without it.
- **No UI library:** keeps the initial application small and makes the visual system easy to evolve.

## Phase boundary

Implemented: responsive landing page, route/layout foundation, frontend health integration, Spring REST health API, environment-based MySQL settings and documentation.

Planned only: all authentication, match, ball, live-update, social, prediction and AI features.
