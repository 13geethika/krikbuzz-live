# Krikbuzz Live Architecture

## 1. Project architecture overview

Krikbuzz Live is a monorepo with a React/Vite single-page client and a separately runnable Spring Boot REST API. The frontend uses a shared Axios client; during local development Vite proxies `/api` to the backend. The API persists matches and ball deliveries in MySQL using Spring Data JPA and Flyway migrations.

Phase 1 established the application shell and health endpoint. Phase 2 adds the demo cricket domain, scoring, scheduled simulation, REST query endpoints and a polled scoreboard. Authentication, WebSockets and AI remain future work.

## 2. High-level architecture

```mermaid
flowchart LR
    Browser[Browser]
    React[React app\nRouter + landing page]
    Hooks[Health and match polling hooks]
    Axios[Central Axios client]
    Vite[Vite dev server\n/api proxy]
    API[Spring Boot REST API]
    MatchController[MatchController]
    BallController[BallHistoryController]
    MatchService[MatchService]
    HistoryService[BallHistoryService]
    Simulator[BallSimulatorService\n3-second scheduled trigger]
    Simulation[MatchSimulationService\ntransaction boundary]
    Scoring[CricketScoringService]
    MatchRepo[MatchRepository]
    BallRepo[BallDeliveryRepository]
    Match[(cricket_matches)]
    Ball[(ball_deliveries)]

    Browser --> React
    React --> Hooks
    Hooks --> Axios
    Axios --> Vite
    Vite -->|REST polling| API
    API --> MatchController --> MatchService --> MatchRepo
    API --> BallController --> HistoryService --> BallRepo
    Simulator --> Simulation
    Simulation --> Scoring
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
- `src/api/client.js` creates the shared Axios client and base URL; `health.js` and `matches.js` hold endpoint functions.
- `src/hooks/useBackendHealth.js` handles health loading/error/retry state.
- `src/hooks/useMatchData.js` loads the match list and sequence-filtered delivery history, appends new deliveries, and polls the REST API every three seconds without overlapping requests.
- `src/styles.css` provides the responsive design and reduced-motion behavior.

Score values and delivery history displayed in the match centre are API responses; they are not hardcoded into UI state.

## 4. Backend architecture and package responsibilities

| Package | Responsibility |
| --- | --- |
| `config` | Startup initialization for the demo match |
| `controller` | HTTP routing and query/path validation |
| `service` | Scoring, match queries, delivery history, simulation, and initialization |
| `repository` | Spring Data JPA persistence operations |
| `entity` | `Match`, `BallDelivery`, and status/extra enums |
| `dto` | API response shapes, without exposing JPA entities |
| `exception` | Not-found errors and consistent API error responses |

Controllers delegate to services. Scoring and persistence are not performed in controller methods. Services use constructor injection.

## 5. Entity relationships

`Match` uses a string ID and stores the match name, teams, status, current innings and that innings' current score (`totalRuns`, `wickets`, `legalBalls`) with timestamps.

`BallDelivery` stores every delivery and references exactly one match through a non-null JPA `ManyToOne` relationship and database foreign key. Its sequence is monotonically allocated per match by the current single simulator instance. The database enforces uniqueness of `(match_id, sequence_number)`. Illegal deliveries are stored like legal deliveries; `legalDelivery` indicates whether the ball consumes one of the six legal balls.

`BallDelivery.innings`, `overNumber` and `ballNumber` snapshot the context at delivery time. `overNumber` is zero-based; `ballNumber` is based on legal balls before the delivery. Wides/no-balls therefore repeat the position of the next legal delivery.

## 6. Ball simulation flow

1. `DemoMatchInitializer` calls `DemoMatchService` during application startup. It checks the exact ID `demo`; an existing match is left untouched.
2. `BallSimulatorService` schedules a tick with Spring scheduling, initially after three seconds and then with a three-second delay after each completion.
3. `MatchSimulationService` opens a transaction, loads the demo match, advances to a fresh innings when the current innings has ten wickets, finds the next delivery sequence, and asks `DemoDeliveryGenerator` for a plausible outcome and participants.
4. `CricketScoringService` applies the delivery to the current match score.
5. The delivery row and changed match row are persisted in the same transaction. A failure is logged and a later scheduled tick can continue.

The simulator does not call AI providers or broadcast over WebSockets. The team rosters are local demo fixtures and switch batting/bowling teams on alternating innings. To honor continuous demo simulation, innings cycle after ten wickets; this is not intended as a complete match lifecycle.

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

`BallHistoryController` validates the ID and non-negative sequence filter. `BallHistoryService` confirms the match exists, queries only that match's deliveries with `seq > since`, sorts ascending, and maps them to DTOs wrapped as `{"balls":[...]}`. `since` defaults to zero. A missing match returns 404; invalid parameters return 400; a known match with no deliveries returns an empty list.

The frontend calls both endpoints through the shared Axios client. It fetches the match, requests deliveries after the last received sequence and appends them to recent history. REST polling runs on a three-second interval; a failed refresh is visible, with retry available.

The Phase 1 `GET /api/health` endpoint and frontend health indicator remain in place.

## 9. Database persistence and configuration

The MySQL datasource uses `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. `backend/.env.example` documents the variables; the existing `spring-dotenv` integration can load a local backend `.env`, or process environment values can be exported. Credentials must not be committed or exposed through `VITE_*` values.

Flyway applies versioned schema under `src/main/resources/db/migration/`. V1 creates:

- `cricket_matches`
- `ball_deliveries`, with the match foreign key and `(match_id, sequence_number)` unique constraint

Hibernate is set to `validate`, so it checks migrated schema rather than applying implicit DDL. Create `krikbuzz_db` and grant the local app user the required migration/runtime privileges before startup. Phase 2 tests use an H2 test profile with migrations disabled and `create-drop` schema.

## 10. Error-handling approach

API match-not-found errors are returned as structured 404 responses. Invalid path/query values return 400. The frontend displays initial loading, unavailable/error, empty, retry and success states; if a periodic refresh fails after a score has loaded, it retains the last score and marks that refresh error. The scheduled simulator logs persistence/generation failures instead of silently reporting success.

## 11. Security considerations

- Database credentials are externalized; `.env` files and build outputs are gitignored.
- The local Vite proxy avoids permissive development CORS configuration.
- Authentication, authorization, JWT, rate limiting, production TLS/reverse-proxy settings and deployment secret management are not implemented in Phase 2.
- The unauthenticated demo endpoints are for local development and must not be exposed as a production match-management API without security controls.

## 12. Current simulator limitation and future coordination

The current simulator assumes exactly one backend instance. Its latest-sequence lookup and scheduled tick are serialized inside the process; the unique database constraint prevents duplicate `(match, seq)` rows but is not a distributed sequence allocator. Running multiple instances can cause sequence conflicts, so multi-instance scheduling is not supported.

Before horizontal scaling, coordinate demo ticks and sequence allocation with a database lock/sequence or distributed scheduler/lock. The scoring and persistence service boundary remains the natural place to preserve transactional state transitions.

## 13. Future WebSocket architecture (planned)

The current client uses REST polling only. A future backend application service can publish committed match events through a WebSocket/STOMP layer, while REST remains the initial snapshot and reconnect-recovery API. Clients should subscribe only to authorized match topics and handle ordering/reconnect/backoff. Multi-instance event delivery will need a broker or equivalent shared event mechanism. No WebSocket endpoint or broadcaster is included in Phase 2.

## 14. Future AI integration (planned)

AI features should be isolated behind backend provider adapters. Requests should use bounded, verified match context and server-side credentials, with timeouts, quotas, safety controls and observability. Generated output must be distinguished from authoritative score data. No AI provider is configured.

## 15. Important architectural decisions and trade-offs

- **Flyway plus Hibernate validation:** repeatable, reviewable schema evolution instead of `ddl-auto=update`; requires migration privileges and migration scripts.
- **Single current-innings snapshot on `Match`:** efficient match list reads; historical delivery events persist, but a full innings/scorecard aggregate is deferred.
- **Per-match monotonic delivery sequence:** simple polling cursor and history ordering; multi-instance sequence allocation must be coordinated in a future scaling phase.
- **REST polling at three seconds:** easy to inspect and operate during Phase 2; WebSockets are deferred.
- **Continuous demo innings cycling:** satisfies the continuously updating demo requirement without claiming a finite completed match lifecycle.
- **Separate simulator and scoring service:** the scheduler triggers generated events; scoring remains reusable and independently testable.

## Phase boundary

Implemented: Phase 1 shell/health plus Phase 2 match and delivery persistence, idempotent demo initialization, scheduled ball simulation, score calculations, match/history APIs and REST-polled frontend scoreboard.

Planned only: authentication/roles, production multi-instance coordination, WebSockets, advanced match lifecycle/scorecards, chat, predictions, leaderboard and AI.
