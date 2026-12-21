# Krikbuzz Live Architecture

## 1. Project architecture overview

Krikbuzz Live is a monorepo with a React/Vite single-page client and a separately runnable Spring Boot API. The frontend uses a shared Axios client for REST snapshots/history and a native WebSocket for live events; Vite proxies `/api` and `/ws` to the backend during development. The API persists match, innings and delivery data in MySQL using Spring Data JPA and Flyway migrations.

Phase 1 established the application shell and health endpoint. Phases 2/2.1 add the demo cricket domain, scoring, finite match lifecycle, scheduled simulation and bounded REST history. Phase 3 adds transaction-committed WebSocket events and REST-based reconnect recovery. Authentication, chat and AI remain future work.

## 2. High-level architecture

```mermaid
flowchart LR
    Browser[Browser]
    React[React app\nRouter + landing page]
    Hooks[Health and live match hook]
    Axios[Central Axios client]
    Socket[Native WebSocket client]
    Vite[Vite dev server\n/api and /ws proxies]
    API[Spring Boot REST API]
    WebSocket[WebSocket endpoint]
    MatchController[MatchController]
    BallController[BallHistoryController]
    MatchService[MatchService]
    HistoryService[BallHistoryService]
    Simulator[BallSimulatorService\n3-second scheduled trigger]
    Simulation[MatchSimulationService\ntransaction boundary]
    Scoring[CricketScoringService]
    EventListener[After-commit event listener]
    EventPublisher[MatchEventPublisher]
    MatchRepo[MatchRepository]
    BallRepo[BallDeliveryRepository]
    Match[(cricket_matches)]
    Ball[(ball_deliveries)]

    Browser --> React
    React --> Hooks
    Hooks --> Axios
    Hooks --> Socket
    Axios --> Vite
    Socket --> Vite
    Vite -->|REST snapshot/history and fallback| API
    Vite -->|WebSocket| WebSocket
    API --> MatchController --> MatchService --> MatchRepo
    API --> BallController --> HistoryService --> BallRepo
    Simulator --> Simulation
    Simulation --> Scoring
    Simulation --> EventPublisher
    EventPublisher --> EventListener
    EventListener --> WebSocket
    Simulation --> MatchRepo
    Simulation --> BallRepo
    MatchRepo --> Match
    BallRepo --> Ball
    Ball -->|match_id foreign key| Match
```

## 3. Frontend architecture

- `src/main.jsx` mounts the client under `BrowserRouter`; `src/App.jsx` defines routes and the shared layout.
- `src/components/` contains the reusable header/footer, backend health status and match centre presentation.
- `src/pages/` contains route-level page components.
- `src/api/client.js` creates the shared Axios client and base URL; `health.js` and `matches.js` hold REST functions and the WebSocket connection factory.
- `src/hooks/useBackendHealth.js` handles health loading/error/retry state.
- `src/hooks/useMatchData.js` loads initial match/history data, applies WebSocket events by sequence, reconnects with exponential backoff and recovers missing history through REST.
- REST history polling continues every three seconds while the socket is unavailable or recovery is pending; connected clients do not rely on regular polling for new scores.
- `src/styles.css` provides the responsive design and reduced-motion behavior.

Score values and delivery history displayed in the match centre are API responses; they are not hardcoded into UI state.

## 4. Backend architecture and package responsibilities

| Package | Responsibility |
| --- | --- |
| `config` | Startup initialization, WebSocket endpoint and origin configuration |
| `controller` | HTTP routing and query/path validation |
| `service` | Scoring, match queries, delivery history, simulation, initialization and event creation |
| `repository` | Spring Data JPA persistence operations |
| `entity` | `Match`, `BallDelivery`, and status/extra enums |
| `dto` | API response shapes, without exposing JPA entities |
| `exception` | Not-found errors and consistent API error responses |
| `websocket` | Match-scoped socket sessions and after-commit event delivery |

Controllers delegate to services. Scoring and persistence are not performed in controller methods. Services use constructor injection.

## 5. Entity relationships

`Match` uses a string ID and stores the match name, teams, status, configurable overs/innings limits, current innings and current score (`totalRuns`, `wickets`, `legalBalls`). It also persists the chase target, result, last delivery sequence and current player rotation state.

`MatchInnings` stores the score, teams, target, completion flag and result for each innings and references one match. This preserves first-innings data when `Match` advances to the chase and supports completed-match summaries.

`BallDelivery` stores every delivery and references exactly one match through a non-null JPA `ManyToOne` relationship and database foreign key. Its sequence is allocated from `Match.lastDeliverySeq` by the current single simulator instance. The database enforces uniqueness of `(match_id, sequence_number)`. Illegal deliveries are stored like legal deliveries; `legalDelivery` indicates whether the ball consumes one of the six legal balls.

`BallDelivery.innings`, `overNumber` and `ballNumber` snapshot the context at delivery time. `overNumber` is zero-based; `ballNumber` is based on legal balls before the delivery. Wides/no-balls therefore repeat the position of the next legal delivery.

## 6. Ball simulation flow

1. `DemoMatchInitializer` calls `DemoMatchService` during application startup. It checks the exact ID `demo`; an existing match is left untouched.
2. `BallSimulatorService` schedules a tick with Spring scheduling, initially after three seconds and then with a three-second delay after each completion.
3. `MatchSimulationService` opens a transaction and returns without generating a delivery if the match is completed. Otherwise it loads persisted batter/bowler state and asks `DemoDeliveryGenerator` for the next event.
4. `CricketScoringService` applies runs, wickets and legal-ball counts. `DemoPlayerRotationService` updates striker/non-striker and chooses a new bowler only at over boundaries.
5. The simulator ends an innings at ten wickets or the configured overs limit. It saves the innings score, starts the chase with a target, or completes the match on a successful chase/tie/innings limit.
6. The delivery, match state and innings state are persisted in the same transaction. A failure is logged and a later scheduled tick can continue.

The simulator does not call AI providers or broadcast over WebSockets. The team rosters are local demo fixtures and switch batting/bowling teams by innings. Completed demo state and historical innings survive backend restarts.

## 7. Scoring calculation flow

`CricketScoringService` is the scoring source of truth:

- Delivery total = runs off the bat + extras.
- Wicket count increments only for a delivery marked as a wicket.
- Wides and no-balls are illegal; byes and leg-byes are legal.
- Legal balls are stored and counted as integers.
- Overs use `legalBalls / 6` as the whole over and `legalBalls % 6` as the ball digit (14 → `2.2`).
- Run rate is calculated as `totalRuns × 6 / legalBalls`, rounded half-up to two decimals; it returns `0.00` when no legal ball exists.

The simulator assigns the legal ball position before applying the current delivery, so an illegal delivery does not consume that position. Delivery sequence increments independently for every delivery.

## 8. REST API communication flow

### `GET /api/matches`

`MatchController` delegates to `MatchService`, which reads matches and returns DTOs containing ID, name, teams, status, innings, score, wickets, legal balls, overs and run rate.

### `GET /api/matches/{id}/balls?since={seq}`

`BallHistoryController` validates the ID, exclusive cursor and limit. `BallHistoryService` confirms the match exists, fetches at most `limit + 1` matching deliveries in ascending order, and maps a bounded page into a DTO with `balls`, `nextCursor` and `hasMore`. The limit is 1–100 and defaults to 20. `cursor` is preferred; legacy `since` remains supported as an exclusive sequence cursor, defaulting to zero. A missing match returns 404; invalid parameters return 400.

The frontend calls both endpoints through the shared Axios client. Initial history starts near `lastDeliverySeq` rather than sequence zero. Later requests continue after the last cursor; if a page indicates more history, the client fetches the remaining pages and deduplicates by sequence. REST polling runs on a three-second interval; a failed refresh is visible, with retry available.

The Phase 1 `GET /api/health` endpoint and frontend health indicator remain in place.

## 9. Database persistence and configuration

The MySQL datasource uses `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. `backend/.env.example` documents the variables; the existing `spring-dotenv` integration can load a local backend `.env`, or process environment values can be exported. Credentials must not be committed or exposed through `VITE_*` values.

Flyway applies versioned schema under `src/main/resources/db/migration/`. V1 creates:

- `cricket_matches`
- `ball_deliveries`, with the match foreign key and `(match_id, sequence_number)` unique constraint

V2 adds match format/lifecycle/player state, backfills delivery sequence and existing innings score summaries, and creates `match_innings`.

Hibernate is set to `validate`, so it checks migrated schema rather than applying implicit DDL. Create `krikbuzz_db` and grant the local app user the required migration/runtime privileges before startup. Phase 2 tests use an H2 test profile with migrations disabled and `create-drop` schema.

## 10. Error-handling approach

API match-not-found errors are returned as structured 404 responses. Invalid path/query values return 400. The frontend displays initial loading, unavailable/error, empty, retry and success states; if REST recovery fails after a score has loaded, it retains the last score and keeps retrying history recovery. The scheduled simulator logs persistence/generation failures instead of silently reporting success.

## 11. Security considerations

- Database credentials are externalized; `.env` files and build outputs are gitignored.
- The local Vite proxy avoids permissive development CORS configuration.
- WebSocket connections are restricted to configured allowed origins, but the match endpoint has no authentication or authorization in this phase.
- Authentication, authorization, JWT, rate limiting, production TLS/reverse-proxy settings and deployment secret management are not implemented in Phase 2.
- The unauthenticated demo endpoints are for local development and must not be exposed as a production match-management API without security controls.

## 12. Current simulator limitation and future coordination

The current simulator assumes exactly one backend instance. Its scheduled ticks and sequence allocation rely on persisted state plus in-process synchronization; the unique database constraint prevents duplicate `(match, seq)` rows but is not a distributed sequence allocator. Running multiple instances can cause sequence conflicts, so multi-instance scheduling is not supported.

Before horizontal scaling, coordinate demo ticks and sequence allocation with a database lock/sequence or distributed scheduler/lock. The scoring and persistence service boundary remains the natural place to preserve transactional state transitions.

## 13. WebSocket event delivery

`MatchSimulationService` creates a delivery event inside the same transaction that stores the delivery, match state and innings state. `MatchEventPublisher` emits a delivery update and, when applicable, innings-completed and match-completed updates. `MatchEventWebSocketListener` uses `@TransactionalEventListener(AFTER_COMMIT)`, so a rollback cannot publish an event for data that was not committed.

The raw WebSocket endpoint is `/ws/matches/{id}`. `MatchWebSocketHandler` maintains per-match session sets and sends JSON payloads containing event type, match ID, delivery sequence/details, updated score and completed innings details when relevant. REST remains the authoritative initial snapshot and recovery API.

The frontend ignores duplicate delivery sequence numbers, applies score/lifecycle events, reconnects with exponential backoff and requests missed deliveries using the REST cursor after reconnect. REST polling remains active while disconnected and while history recovery is pending. Multi-instance event delivery will need a broker or equivalent shared event mechanism.

## 14. Future AI integration (planned)

AI features should be isolated behind backend provider adapters. Requests should use bounded, verified match context and server-side credentials, with timeouts, quotas, safety controls and observability. Generated output must be distinguished from authoritative score data. No AI provider is configured.

## 15. Important architectural decisions and trade-offs

- **Flyway plus Hibernate validation:** repeatable, reviewable schema evolution instead of `ddl-auto=update`; requires migration privileges and migration scripts.
- **Current-innings snapshot plus `MatchInnings`:** the match list reads current state directly while each innings score/result is preserved through transitions.
- **Per-match monotonic delivery sequence:** simple polling cursor and history ordering; multi-instance sequence allocation must be coordinated in a future scaling phase.
- **Bounded cursor pagination:** protects initial history loads from retrieving the entire match while retaining the legacy `since` query.
- **WebSocket updates with REST recovery:** responsive live updates while retaining REST as the source for snapshots and missed history.
- **Single-instance scheduled simulator:** intentionally simple for the local demo; it stops after a finite match lifecycle and needs coordination before horizontal scaling.
- **Separate simulator and scoring service:** the scheduler triggers generated events; scoring remains reusable and independently testable.

## Phase boundary

Implemented: Phase 1 shell/health plus Phase 2/2.1 match, innings and delivery persistence, idempotent demo initialization, limited-overs match lifecycle, player rotation, scheduled simulation, score calculations, bounded history APIs, WebSocket events and reconnecting frontend match updates.

Planned only: authentication/roles, production multi-instance coordination/broker, chat, predictions, leaderboard and AI.

Runtime verification limitation: focused tests and frontend checks passed, but the local Spring Boot launch/build could not be completed because Maven is unavailable to the system Java toolchain. The MySQL Flyway migration and live REST/WebSocket endpoint were not exercised in this environment.
