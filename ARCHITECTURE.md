# Krikbuzz Live Architecture

## 1. Project architecture overview

Krikbuzz Live is a monorepo with a React/Vite single-page client and a separately runnable Spring Boot API. The frontend uses a shared Axios client for REST snapshots/history/commentary/Ask the Match/predictions/discussion and a native WebSocket for live events; Vite proxies `/api` and `/ws` to the backend during development, while production builds use configured API and WebSocket origins. The API persists match cycles, innings, deliveries, commentary, predictions and discussion data in MySQL using Spring Data JPA and Flyway migrations. Maven Wrapper pins the backend build tool and a GitHub Actions workflow is configured for application builds and MySQL migrations; the latest workflow result was not verified in this task.

Phase 1 established the application shell and health endpoint. Phases 2/2.1 add the demo cricket domain, scoring, lifecycle and bounded REST history. The Round 2 demo lifecycle retains ID `demo`, rolls over to new match cycles indefinitely and preserves delivery sequence/history. Phase 3/3.1 add transaction-committed WebSocket events and ordered REST recovery. Phase 4 adds optional Gemini commentary generation with deterministic fallback and Free Tier quota protection. Phase 5 adds Ask the Match, grounded in persisted match context (including bat-runs top scorer excluding extras) with optional Gemini and deterministic fallback. Phase 6 adds persisted run-bucket predictions, deterministic scoring, a match leaderboard and WebSocket result events. Phase 7 adds match-specific persistent discussion, replies, pagination and WebSocket recovery. Spring Security + HS256 Bearer JWT authentication (`fan` and `admin` roles, admin-only `/simulate`) and the **5 messages per 10 seconds** per-user sliding-window chat limiter + strengthened moderation are now implemented. Multi-instance scaling (Redis pub/sub, distributed rate limiting) remains future work.

## 2. High-level architecture

```mermaid
flowchart LR
    Browser[Browser]
    React[React app\nFeature router + responsive shell]
    Hooks[Health and live match hook]
    AskPanel[Ask the Match panel\nsession-local conversation]
    PredictionPanel[Fan Predictions panel\nlocal demo participant]
    DiscussionPanel[Match Discussion panel\nreplies and bounded history]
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
    CommentaryListener[Async after-commit commentary listener]
    CommentaryService[Commentary generation service]
    Gemini[Optional Gemini provider]
    GeminiClient[Shared Gemini text client]
    AskController[AskMatchController]
    AskService[AskMatchService]
    AskContext[PersistedAskMatchContextLoader]
    PredictionController[FanPredictionController]
    PredictionService[FanPredictionService]
    DiscussionController[MatchDiscussionController]
    ChatController[MatchChatController]
    Moderation[ChatModerationService]
    DiscussionService[MatchDiscussionService]
    PredictionResolution[PredictionResolutionService]
    PredictionRepo[MatchPredictionRepository]
    LeaderboardRepo[MatchLeaderboardRepository]
    ParticipantRepo[FanParticipantRepository]
    DiscussionRepo[MatchDiscussionMessageRepository]
    CommentaryRepo[MatchCommentaryRepository]
    MatchRepo[MatchRepository]
    BallRepo[BallDeliveryRepository]
    Match[(cricket_matches)]
    Ball[(ball_deliveries)]
    Commentary[(match_commentary)]
    Prediction[(match_predictions)]
    Participants[(fan_participants)]
    Leaderboard[(match_leaderboard_entries)]
    Discussion[(match_discussion_messages)]

    Browser --> React
    React --> Hooks
    React --> AskPanel
    React --> PredictionPanel
    React --> DiscussionPanel
    Hooks --> Axios
    AskPanel --> Axios
    PredictionPanel --> Axios
    DiscussionPanel --> Axios
    Hooks --> Socket
    Axios --> Vite
    Socket --> Vite
    Vite -->|REST snapshot/history and fallback| API
    Vite -->|WebSocket| WebSocket
    API --> MatchController --> MatchService --> MatchRepo
    API --> BallController --> HistoryService --> BallRepo
    API --> AskController --> AskService --> AskContext
    API --> PredictionController --> PredictionService
    API --> DiscussionController --> DiscussionService
    API --> ChatController --> Moderation
    DiscussionController --> Moderation
    ChatController --> DiscussionService
    PredictionService --> MatchRepo
    PredictionService --> PredictionRepo
    PredictionService --> LeaderboardRepo
    PredictionService --> ParticipantRepo
    DiscussionService --> DiscussionRepo
    DiscussionService --> ParticipantRepo
    DiscussionService --> MatchRepo
    DiscussionService --> EventPublisher
    AskContext --> MatchRepo
    AskContext --> BallRepo
    AskContext --> InningsRepo[MatchInningsRepository]
    AskService --> GeminiClient
    Simulator --> Simulation
    Simulation --> Scoring
    Simulation --> PredictionResolution
    PredictionResolution --> BallRepo
    PredictionResolution --> PredictionRepo
    PredictionResolution --> LeaderboardRepo
    PredictionResolution --> EventPublisher
    Simulation --> EventPublisher
    EventPublisher --> EventListener
    EventListener --> WebSocket
    EventPublisher --> CommentaryListener
    CommentaryListener --> CommentaryService
    CommentaryService --> Gemini
    Gemini --> GeminiClient
    CommentaryService --> CommentaryRepo
    CommentaryRepo --> Commentary
    Simulation --> MatchRepo
    Simulation --> BallRepo
    MatchRepo --> Match
    BallRepo --> Ball
    Ball -->|match_id foreign key| Match
    Commentary -->|match and delivery foreign keys| Match
    PredictionRepo --> Prediction
    Prediction -->|match and participant foreign keys| Match
    Prediction --> Participants
    LeaderboardRepo --> Leaderboard
    Leaderboard -->|match and participant foreign keys| Match
    DiscussionRepo --> Discussion
    Discussion -->|match foreign key| Match
    Discussion --> Participants
    Discussion -->|optional parent-message foreign key| Discussion
    Leaderboard --> Participants
```

The production hosting layout is separate from the local Vite proxy: a static frontend host connects over HTTPS/WSS to one Spring Boot container, which connects to a managed MySQL instance. This is a recommended target architecture and has not yet been deployed.

## 3. Frontend architecture

- `src/main.jsx` mounts `app/App.jsx`. `src/app/router.jsx` centralizes the browser history router and feature route registrations; `src/app/layouts/AppLayout.jsx` keeps the responsive header/footer visible while route content changes.
- Feature ownership is under `src/modules/`: `home` provides the API-backed dashboard; `matches` provides the match list, match detail and innings summaries; `live-score` owns score synchronization, the scoreboard and recent-delivery timeline; `commentary`, `ask-match`, `predictions` and `discussions` own their match-centre panels and relevant state.
- Route-level pages are lazy-loaded through `React.lazy` and `Suspense`. `LazyRoute` provides a page loading state and error boundary; match detail also isolates each feature panel behind an error boundary. A friendly wildcard route handles 404s.
- `src/components/ui/` contains shared badges, buttons, cards, tabs, team/status markers, page headers, skeletons and feedback states. `src/components/navigation/` and `src/components/feedback/` hold the app shell navigation and backend health display.
- `src/services/api/client.js` creates the shared Axios client and base URL; `health.js` and `matches.js` contain REST functions. `src/services/websocket/` builds environment-aware WS/WSS URLs in the form `/ws?matchId={id}&since={seq}` and creates the native match socket.
- `VITE_API_BASE_URL` may be a same-origin `/api` path or a full HTTPS API base. `VITE_WEBSOCKET_BASE_URL` selects the backend origin; HTTPS is upgraded to WSS and explicit WSS URLs remain secure. `VITE_BACKEND_URL` is used only by the Vite development proxy.
- `src/hooks/useBackendHealth.js` handles health loading/error/retry state. `src/modules/live-score/hooks/useMatchData.js` loads the requested or default match, bounded ball history and commentary, applies WebSocket events by sequence, reconnects with exponential backoff and recovers missed data through REST. It forwards persisted discussion and prediction events to their panels.
- `MatchUpdateBuffer` applies only contiguous delivery sequences, merges score snapshots monotonically by sequence and cycle, holds lifecycle events until their associated delivery has been reconciled, and keys innings by cycle plus innings number.
- `src/modules/commentary/components/CommentaryPanel.jsx` renders newest-first commentary, event context and source with loading/empty/unavailable states. `AskMatchPanel` submits suggested or typed questions and preserves its in-memory conversation while users switch match tabs.
- `FanPredictionsPanel` loads the open window, local participant results and leaderboard. `MatchDiscussionPanel` handles message/reply composition, newest-first rendering, older-message pagination, ID deduplication and bounded REST recovery after reconnect. Inactive tab panels remain mounted so typed or session-local state is not discarded when switching tabs.
- `src/modules/predictions/hooks/predictionParticipant.js` persists a clearly labelled local demo participant ID shared by predictions and discussion. Feature reducers handle loading/submission transitions; the live-score module's merge functions deduplicate persisted IDs.
- REST history polling continues every three seconds while the socket is unavailable or recovery is pending; connected clients do not rely on regular polling for new scores.
- `src/styles/tokens.css`, `typography.css`, `global.css` and `components.css`, plus module-owned stylesheets, define the navy/charcoal surfaces, lime accent, responsive breakpoints, focus states and reduced-motion behavior. No CSS framework is required.
- `/` displays live data and explicit empty states; `/matches` lists returned matches; `/matches/:matchId` loads the requested match. The `tab` query parameter selects scorecard, commentary, Ask the Match, predictions or discussion without inventing fields absent from the API.
- `tests/` contains Node unit tests and Vitest/Testing Library UI tests (jsdom) for navigation, lazy fallbacks, error boundaries, empty/error states, score cards, scoreboards, live rerendering and 404 handling.

Score values, match statuses, innings and delivery history displayed in the match centre are API responses; they are not hardcoded into UI state. The API does not expose venue metadata, scheduled fixtures or individual player scorecards, so the UI reports those absences instead of fabricating data. Archived records that exceed their configured overs limit are explicitly labelled as historical and displayed without modifying the persisted values.

## 4. Backend architecture and package responsibilities

| Package | Responsibility |
| --- | --- |
| `config` | Startup initialization, REST CORS allowlist, WebSocket endpoint and origin configuration |
| `controller` | HTTP routing and request validation, including chat, discussion and fan prediction endpoints |
| `service` | Scoring, match queries, delivery history, simulation/cycle initialization, chat moderation, commentary, Ask context/generation, prediction submission and resolution |
| `repository` | Spring Data JPA persistence operations, including predictions and ranked leaderboard queries |
| `entity` | Match, innings, delivery, commentary, participant, prediction and leaderboard persistence models |
| `dto` | API response shapes, without exposing JPA entities |
| `exception` | Not-found errors and consistent API error responses |
| `websocket` | Match-scoped socket sessions and after-commit event delivery |

Controllers delegate to services. Scoring and persistence are not performed in controller methods. Services use constructor injection.

## 5. Entity relationships

`Match` uses a string ID and stores the match name, teams, status, configurable overs/innings limits, current cycle, current innings and current score (`totalRuns`, `wickets`, `legalBalls`). It also persists the chase target, result, last delivery sequence and current player rotation state. Sequence numbers are monotonic across demo cycles.

`MatchInnings` stores the cycle number, score, teams, target, completion flag and result for each innings and references one match. Its unique key is `(match_id, cycle_number, innings_number)`, so innings numbers may restart in a new cycle without overwriting history.

`BallDelivery` stores every delivery and references exactly one match through a non-null JPA `ManyToOne` relationship and database foreign key. Each row also stores its cycle and innings. Its sequence is allocated from `Match.lastDeliverySeq` by the current single simulator instance. The database enforces uniqueness of `(match_id, sequence_number)`. Illegal deliveries are stored like legal deliveries; `legalDelivery` indicates whether the ball consumes one of the six legal balls.

`BallDelivery.innings`, `overNumber` and `ballNumber` snapshot the context at delivery time. `overNumber` is zero-based; `ballNumber` is based on legal balls before the delivery. Wides/no-balls therefore repeat the position of the next legal delivery.

`MatchCommentary` stores one generated or fallback entry per `(match_id, delivery_sequence, event_type)`. It references the match and persisted delivery sequence, and records the innings/over/ball context, batter, bowler, commentary source (`GEMINI` or `FALLBACK`), text and timestamp. The unique database constraint enforces event idempotency even if an event is delivered more than once.

`FanParticipant` stores display names and participant IDs linked one-to-one with authenticated `app_users` accounts (`user-<uuid>`), plus compatibility for legacy `local-...` rows. `MatchPrediction` stores the participant's run bucket (0–5, 6–10 or 11+ total runs) and wicket pick for one `(match, cycle, innings, over)` window, plus actual results, resolution state and awarded points. A database unique constraint prevents more than one prediction per participant/window. `MatchLeaderboardEntry` stores points and accuracy counters per participant and match, with a unique `(match, participant)` constraint.

`MatchDiscussionMessage` stores a message's match, participant, optional parent message, trimmed content and creation time. Match and participant foreign keys are required; replies refer to a parent row and the service ensures the parent belongs to the same match. The database indexes `(match_id, id)` for cursor queries and `parent_message_id` for reply lookups. The 500-character limit is enforced by request validation and the column size. Discussion rows are independent of delivery/scoring transactions and remain available after match completion.

## 6. Ball simulation flow

1. `DemoMatchInitializer` repairs legacy format metadata and initializes the match selected by `DEMO_MATCH_ID` (default `demo`). Setting a new unique `demo-*` ID archives previous live demo runs without deleting their match, innings or delivery records; the selected ID is created only when absent.
2. `BallSimulatorService` schedules a tick with Spring scheduling, initially after three seconds and then with a three-second delay after each completion.
3. `MatchSimulationService` opens a transaction and returns without generating a delivery if the match is completed. Otherwise it loads persisted batter/bowler state and asks `DemoDeliveryGenerator` for the next event.
4. `CricketScoringService` applies runs, wickets and legal-ball counts. `DemoPlayerRotationService` updates striker/non-striker and chooses a new bowler only at over boundaries.
5. The simulator ends an innings at ten wickets or the configured overs limit. It saves the innings score, starts the chase with a target, or completes the match on a successful chase/tie/innings limit. Once the configured demo match completes, it persists the final cycle and starts the next cycle with a cleared current score while retaining all historical rows and the sequence. A live demo cycle is left untouched on restart; a terminal/archived demo starts a new cycle.
6. The delivery, match state and innings state are persisted in the same transaction. A failure is logged and a later scheduled tick can continue.
7. Any completed prediction window is resolved within the delivery transaction from persisted deliveries. The prediction and leaderboard rows update atomically with the score; after commit, `PREDICTION_RESOLVED` is sent through the existing match event stream.
8. Delivery and lifecycle events are dispatched after commit. A bounded async executor loads the committed delivery, innings and result snapshot, then generates and persists commentary outside the scoring transaction. Provider failures or disabled Gemini use deterministic text built from persisted values.

The simulator does not call AI providers. The team rosters are local demo fixtures and switch batting/bowling teams by innings. Completed cycle data and delivery history survive backend restarts; an archived legacy cycle with invalid overs remains historical rather than being clamped.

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

### `GET /api/matches/{id}/commentary?limit={n}`

`CommentaryController` validates the match ID and a 1–100 limit. `CommentaryQueryService` verifies the match exists and returns a bounded page ordered by creation time and ID descending. The DTO includes event type, source, text, player names and innings/over/ball context. The frontend merges REST results with WebSocket entries by match, sequence and event type to avoid duplicates and keep the newest entry first.

### `POST /api/matches/{id}/ask`

`AskMatchController` validates a `question` request body (1–500 characters) and delegates to `AskMatchService`. `PersistedAskMatchContextLoader` reads the current match, persisted innings summaries and latest ten deliveries in a read-only transaction. It derives current run rate, wickets remaining, balls/overs remaining and required run rate from those records. The transaction completes before the optional Gemini request, keeping provider latency separate from scoring transactions.

The shared Gemini text-generation client is used by both commentary and Ask the Match. The assistant receives only the question and verified match facts. Empty/disabled/failed Gemini responses and answers containing unverified numeric claims use a deterministic answer from the same loaded context. A missing match returns 404; invalid questions return 400. The frontend keeps the resulting conversation in memory for the current page session; it does not create conversation records or alter scoring state.

The Phase 1 `GET /api/health` endpoint and frontend health indicator remain in place.

### `POST /api/matches/{id}/chat`

The brief-compatible chat route requires Bearer auth, accepts `{ "text": "..." }`, attributes the message to the authenticated user on the server, and delegates persistence to `MatchDiscussionService`. The existing discussion post/reply routes share the same `ChatModerationService` and per-user **5 messages per 10 seconds** sliding-window limiter (HTTP `429` + `Retry-After`). Local NFKC/leetspeak/repeat abuse checks and optional Gemini classification return HTTP `422` without consuming a quota slot. Match/parent existence is validated before consuming quota or calling Gemini. The in-memory limiter remains per JVM process.

### Fan prediction APIs

- `GET /api/matches/{id}/predictions/open?participantId={id}` returns the next prediction window, its innings/over, legal-ball progress and whether this participant already submitted.
- `POST /api/matches/{id}/predictions` accepts a validated `participantId`, innings, zero-based `overNumber`, `predictedRunBucket` (`0`, `1`, or `2`) and `wicketInOver`. The run buckets are 0–5, 6–10 and 11+ runs. A row lock on the match serializes this deadline check with delivery recording; the unique key is a second guard against duplicate submissions.
- `GET /api/matches/{id}/predictions/results?participantId={id}` returns that participant's submissions and outcomes, newest first.
- `GET /api/matches/{id}/leaderboard?limit={n}` returns a bounded ranked list. Ranking is by total points descending, exact-run count descending, correct-wicket count descending, then participant ID ascending.

`PredictionResolutionService` aggregates `BallDelivery.totalRuns` and wicket flags for the cycle/innings/over. It resolves after six legal deliveries or when that innings ends early; wides and no-balls contribute their stored total runs but not the legal-ball count, while byes and leg-byes are legal. Exact bucket earns 10 points, an adjacent bucket earns 3 and all other buckets earn 0. Wicket guesses are stored and counted only as a leaderboard tie-breaker, not as a point award. Pessimistic row locking and the persisted `resolved` flag prevent duplicate scoring. Resolved rows and leaderboard counters commit in the same transaction as the delivery. The result event is published only after that transaction commits. Authenticated prediction writes derive `participantId` exclusively from the Bearer JWT principal on the server.

### Match discussion APIs

- `GET /api/matches/{id}/discussion?limit={n}` returns a newest-first page (default 20, bounded 1–100).
- `GET /api/matches/{id}/discussion?beforeId={id}&limit={n}` returns older messages before an exclusive persisted ID cursor.
- `GET /api/matches/{id}/discussion?afterId={id}&limit={n}` returns messages newer than the cursor in a bounded recovery sequence; the response carries `messages`, `nextCursor` and `hasMore`.
- `POST /api/matches/{id}/discussion` posts `{ "participantId": "local-…", "content": "…" }`.
- `POST /api/matches/{id}/discussion/{messageId}/replies` creates a reply only when its parent is part of the same match.

`MatchDiscussionService` validates match/parent scope, obtains the same local demo participant record used for predictions and saves the content in a discussion-only transaction. Content is trimmed, required and limited to 500 characters. A `DISCUSSION_MESSAGE` event carries the persisted response (including message ID and parent context); the existing `@TransactionalEventListener(AFTER_COMMIT)` path ensures it is broadcast only after the insert commits. The frontend merges event and REST responses by message ID, requests `afterId` recovery after reconnect, and loads older messages on demand. Initial loading retrieves only one page rather than the full conversation. Posting remains enabled after match completion.

## 9. Database persistence and configuration

The MySQL datasource uses `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. `backend/.env.example` documents local configuration; the existing `spring-dotenv` integration can load a local backend `.env`, or process environment values can be exported. Credentials must not be committed or exposed through `VITE_*` values.

Flyway applies versioned schema under `src/main/resources/db/migration/`. V1 creates:

- `cricket_matches`
- `ball_deliveries`, with the match foreign key and `(match_id, sequence_number)` unique constraint

V2 adds match format/lifecycle/player state, backfills delivery sequence and existing innings score summaries, and creates `match_innings`.
V3 creates `match_commentary`, its match/delivery foreign keys, event uniqueness constraint and latest-entry index.
V4 creates `fan_participants`, `match_predictions` and `match_leaderboard_entries`, including per-window/participant uniqueness, match/participant foreign keys and indexes for resolution/ranking.
V5 creates `match_discussion_messages` with required match/participant foreign keys, an optional self-reference for replies and a match/ID cursor index.
V6 adds a cycle number to match, innings, delivery and prediction state, normalizes historical innings numbers into cycle/innings pairs, and changes prediction values to the three supported run buckets. It preserves match/delivery rows and does not reset sequence numbers.

V7 creates `app_users` with unique `email` and `participant_id` constraints, BCrypt `password_hash`, `role` (`FAN`/`ADMIN`), and foreign key to `fan_participants`.

Hibernate is set to `validate`, so it checks migrated schema rather than applying implicit DDL. Create `krikbuzz_db` and grant the local app user the required migration/runtime privileges before startup. Backend unit/integration tests use an H2 test profile with migrations disabled and `create-drop` schema.

The `mysql-it` Maven profile runs a separate MySQL-backed migration test. Its `mysql-it` Spring profile connects to the configured `DB_URL`, runs Flyway with checksum validation, validates JPA mappings, and checks expected table and foreign-key metadata. Run it against a disposable schema because Flyway may apply any unapplied migrations. GitHub Actions is configured to provision a fresh MySQL 8.0.45 database for this profile. V6 has not been applied to MySQL in this task; H2 tests disable Flyway and do not validate MySQL syntax or migration data preservation. The existing MySQL database must not be used as a migration target without a backup and explicit approval.

The `prod` Spring profile keeps Hibernate in `validate` mode, enables Flyway migration/checksum validation, disables Flyway clean operations, trusts forwarded headers from the hosting proxy, and enables graceful shutdown. Flyway can use `DB_MIGRATION_USERNAME`/`DB_MIGRATION_PASSWORD` independently; if unset, it falls back to the datasource credentials. Spring Boot runs Flyway during application startup before JPA schema validation and application readiness.

## 10. Error-handling approach

API match-not-found errors are returned as structured 404 responses. Invalid path/query values return 400. The frontend displays layout-matched skeletons, unavailable/error and empty states, retry controls and API-backed content. Route and feature error boundaries show a safe message and retry/home navigation without exposing a stack trace. If REST recovery fails after a score has loaded, it retains the last score and keeps retrying history recovery. Commentary provider failures use the deterministic fallback; commentary API retrieval failures are shown as unavailable without replacing the match score. The scheduled simulator logs persistence/generation failures instead of silently reporting success.

Prediction conflicts (a closed window or duplicate submission) return 409; invalid participant/prediction values return 400 and missing matches return 404. The frontend retains results while loading and merges WebSocket resolutions with REST data by prediction ID.

Discussion returns structured 404 errors for missing matches or parent messages, and 400 for blank/overlong content, invalid IDs, invalid limits or mutually exclusive cursors. The UI shows loading, empty, unavailable/error, retry and posting states while retaining already received messages. It deduplicates persisted IDs across live events, recovery pages and initial REST results.

The chat moderation filter returns 422 for configured abusive threat phrases and 429 for rate limiting; the frontend surfaces those states distinctly. The limiter is in-memory and the moderation vocabulary is intentionally narrow.

## 11. Security considerations

- Database credentials are externalized; `.env` files and build outputs are gitignored.
- The local Vite proxy avoids permissive development CORS configuration.
- REST and WebSocket connections are restricted to exact configured frontend origins (`CORS_ALLOWED_ORIGINS` and `WEBSOCKET_ALLOWED_ORIGINS`); API CORS does not enable credentials.
- WebSocket connections have no authentication or authorization in this phase.
- Gemini is called only from the backend. `GEMINI_API_KEY` must remain server-side; prompts contain only the question and verified match context needed for Ask, or verified delivery context for commentary. Requests have connect/request timeouts, Gemini invocation defaults off, and provider failures fall back without exposing provider response bodies or credentials in API responses. Ask questions are treated as untrusted input.
- Authentication and authorization are implemented via Spring Security (`SecurityConfig`), `BCryptPasswordEncoder`, and HS256 Bearer JWT (`JwtService`, `JwtAuthenticationFilter`). Signup always assigns `fan`; `POST /api/matches/{id}/simulate` requires `ROLE_ADMIN`. Stateless JWTs remain valid until expiry (`JWT_EXPIRATION_SECONDS`, default 24h) even if a user is deleted or demoted.
- `/api/auth/login`, `/api/auth/signup`, and `/api/matches/{id}/ask` do not yet have dedicated rate limiting. The **5 messages per 10 seconds** per-user chat limiter and strengthened moderation are single-process controls and do not coordinate across multiple instances.
- Prediction, chat, and discussion writes bind ownership strictly to `user.participantId()` from the authenticated principal; client-supplied `participantId` values are ignored.
- Live WebSockets (`/ws`) are intentionally read-only/public for score streaming so clients can watch without mutating state. TLS termination and trusted proxy configuration are provided by the hosting platform.

## 12. Current simulator limitation and future coordination

The current simulator assumes exactly one backend instance. Its scheduled ticks and sequence allocation rely on persisted state plus in-process synchronization; the unique database constraint prevents duplicate `(match, seq)` rows but is not a distributed sequence allocator. Running multiple instances can cause sequence conflicts, so multi-instance scheduling is not supported.

Before horizontal scaling, coordinate demo ticks and sequence allocation with a database lock/sequence or distributed scheduler/lock. The scoring and persistence service boundary remains the natural place to preserve transactional state transitions.

## 13. WebSocket event delivery

`MatchSimulationService` creates a delivery event inside the same transaction that stores the delivery, match state and innings state. `MatchEventPublisher` emits a delivery update and, when applicable, innings-completed and match-completed updates. `MatchEventWebSocketListener` uses `@TransactionalEventListener(AFTER_COMMIT)`, so a rollback cannot publish an event for data that was not committed.

The public socket endpoint is `/ws?matchId={id}&since={seq}`. Delivery messages use lowercase `"type":"ball"` and include `matchId`, `seq` and the persisted `delivery`; new live messages include the score snapshot. Replay messages are sent in ascending sequence and include the persisted delivery data; their score snapshot is null, so REST snapshots remain authoritative for score state. The subscriber is registered before replay begins, and deliveries committed during replay are buffered/replayed before live delivery resumes. Lifecycle events retain their event types and include the sequence and updated score. Discussion messages use the same event path and carry a persisted message ID; the message ID, not the delivery sequence, is the deduplication key.

REST remains authoritative for initial snapshots and recovery: `GET /api/matches/{id}/balls?since={seq}` returns a `balls` envelope plus cursor metadata, and discussion recovery uses `afterId`. The frontend passes its last confirmed delivery sequence when reconnecting, deduplicates delivery IDs and reconciles score/lifecycle snapshots monotonically by cycle and sequence.

The frontend ignores duplicate delivery sequence numbers, applies score/lifecycle events, reconnects with exponential backoff and requests missed deliveries using the REST cursor after reconnect. REST polling remains active while disconnected and while history recovery is pending. Multi-instance event delivery will need a broker or equivalent shared event mechanism.

## 14. Commentary generation and AI integration

Phase 4 implements event commentary behind the `CommentaryProvider` interface. `CommentaryEventListener` observes delivery and lifecycle events only after the scoring transaction commits, and dispatches work to the bounded `commentaryTaskExecutor`. `PersistedCommentaryContextLoader` reads the committed match, delivery and the innings identified by the delivery's cycle and innings number. If the demo has already rolled into a later cycle, completion commentary uses the historical innings result rather than the new cycle's live match snapshot. `GeminiCommentaryProvider` calls the configured Gemini model only when `AI_COMMENTARY_ENABLED=true` and a server-side `GEMINI_API_KEY` is present. `CommentaryGenerationService` rejects generated lines containing numeric claims absent from verified prompt facts; disabled, empty or failed provider responses use `DeterministicCommentaryFallback`. The source is persisted and exposed to clients.

Commentary is published to the existing match WebSocket only after its own persistence transaction commits. `GET /api/matches/{id}/commentary` is the authoritative reconnect/recovery source.

Phase 5 adds `AskMatchService`, `AskMatchContextLoader` and `PersistedAskMatchContextLoader`. The loader combines current match state, completed innings and the latest ten persisted deliveries. `AskMatchService` calls the same `GeminiTextGenerationClient` used by commentary when `GEMINI_AI_ENABLED=true`; commentary retains its independent `AI_COMMENTARY_ENABLED` switch. The provider call occurs after the read-only context transaction. If generation is unavailable or unverified numeric claims appear, a deterministic answer is returned. Ask is a request/response REST feature, not a match WebSocket event; it does not mutate or broadcast scoring state.

## 15. Ask the Match data and answer flow

1. The frontend posts a question to `/api/matches/{id}/ask`; questions are not persisted.
2. The context loader verifies the match exists and reads its current score, innings records and up to ten latest deliveries.
3. Run rate and chase figures are derived from persisted integer run/ball counts. Overs use the existing scoring formatter.
4. The context loader transaction ends before Gemini generation begins.
5. The shared provider is optional; the deterministic fallback uses the same verified snapshot if the feature is disabled, provider fails, or the generated response contains an unverified number.
6. The frontend adds the answer to page-local state and shows loading/error status. Reloading the page clears the conversation.

Gemini output is not authoritative. The match API and persisted score remain the source of truth; no AI-generated result or statistic is written back into match state.

## 16. Fan prediction transaction and scoring rules

The client requests the current open window and submits one prediction before its target over begins. The server reads the current match and last delivery for that innings to identify the upcoming over. An illegal delivery closes the window just like any other first delivery because eligibility is based on whether a delivery for that over exists, not solely on legal-ball count.

Prediction submission obtains the same pessimistic match-row lock used by `MatchSimulationService`, checks the window/deadline and inserts the participant/prediction. This serializes submission against delivery creation for the assumed single backend instance. A unique database key prevents same-window duplicates even if a future caller bypasses the application check.

When an over reaches six legal deliveries or an innings ends, resolution totals every persisted delivery for that over. Exact run bucket awards 10 points, an adjacent bucket awards 3 and otherwise 0. Wicket predictions do not award points but are counted as a deterministic leaderboard tie-breaker after points and correct run buckets. Wides/no-balls are included in run totals and do not advance legal-ball count; byes/leg-byes are included and do advance it. The prediction row, participant leaderboard counters and score update are committed together, making retries idempotent. `PREDICTION_RESOLVED` is emitted through the current after-commit event path; REST results and leaderboard endpoints remain the recovery source.

## 17. Important architectural decisions and trade-offs

- **Flyway plus Hibernate validation:** repeatable, reviewable schema evolution instead of `ddl-auto=update`; requires migration privileges and migration scripts.
- **Current-innings snapshot plus `MatchInnings`:** the match list reads current state directly while each innings score/result is preserved through transitions.
- **Per-match monotonic delivery sequence:** simple polling cursor and history ordering; multi-instance sequence allocation must be coordinated in a future scaling phase.
- **Bounded cursor pagination:** protects initial history loads from retrieving the entire match while retaining the legacy `since` query.
- **WebSocket updates with REST recovery:** responsive live updates while retaining REST as the source for snapshots and missed history.
- **Feature-owned frontend modules and shared visual primitives:** keeps page/panel state near its feature while centralizing routing, API/WebSocket clients, design tokens, feedback and navigation. The design intentionally does not fabricate venue or player-level statistics absent from the API.
- **Persisted match discussion:** stable message IDs and exclusive cursors support deduplication and reconnect recovery; a bounded newest-first initial page avoids loading an unbounded conversation.
- **Non-destructive demo reset:** selecting a new `DEMO_MATCH_ID` archives prior live demo IDs instead of deleting historical scores or deliveries. Legacy overs beyond the configured format are retained and labelled as archived history rather than clamped.
- **Single-instance scheduled simulator:** intentionally simple for the local demo; the configured demo starts successive cycles, but scheduling and sequence allocation still need coordination before horizontal scaling.
- **Separate simulator and scoring service:** the scheduler triggers generated events; scoring remains reusable and independently testable.

## 18. Reproducible build and deployment artifacts

`backend/mvnw` and `backend/mvnw.cmd` use Maven Wrapper 3.3.2 scripts to provision Maven 3.9.12. The Maven distribution URL and SHA-256 are committed in `backend/.mvn/wrapper/maven-wrapper.properties`; no Maven installation or downloaded wrapper JAR is required. `project.build.outputTimestamp` normalizes archive timestamps and the Maven JAR plugin is explicitly versioned.

The GitHub Actions workflow is configured to select Temurin Java 21 and pin Node 22.12.0 and MySQL 8.0.45. It is intended to run `mvnw -Pmysql-it clean verify`, frontend `npm ci`/tests/lint/build, then rebuild the backend JAR and compare the bytes. Successful runs upload the executable Spring Boot JAR and `frontend/dist/` as CI artifacts. The current workflow status and repeatable packaging result were not checked in this task.

`backend/Dockerfile` packages the application in a Java 21 multi-stage image and runs it as a non-root user. `backend/.dockerignore` excludes local environment files and build output. The image defaults to the `prod` Spring profile and consumes the host-provided `PORT`; CI currently verifies the JAR, not the container image.

## 19. Hosting topology and deployment flow

Recommended deployment:

```mermaid
flowchart LR
    Browser[Browser]
    Pages[Cloudflare Pages\nReact/Vite static build]
    Api[Railway or other container host\nSpring Boot: one replica]
    Db[(Managed MySQL\nsame region/private network)]
    Browser -->|HTTPS REST| Pages
    Browser -->|HTTPS and WSS| Api
    Pages -->|VITE_API_BASE_URL| Api
    Pages -->|VITE_WEBSOCKET_BASE_URL| Api
    Api -->|DB_URL / TLS| Db
```

The frontend is built with `VITE_API_BASE_URL=https://<api-domain>/api` and `VITE_WEBSOCKET_BASE_URL=https://<api-domain>`. The WebSocket client upgrades the HTTPS origin to WSS. The backend allowlists the exact frontend origin for both REST CORS and WebSocket handshakes. Cloudflare Pages uses `frontend/public/_redirects` to route unknown SPA paths to `index.html`.

The backend container sets `SPRING_PROFILES_ACTIVE=prod`, listens on `PORT` (falling back to `SERVER_PORT`/8080), and serves `/api/health` for the host health check. On startup it connects to MySQL, applies pending Flyway migrations, validates applied migration checksums, validates Hibernate mappings, and runs the demo initializer. A migration failure prevents successful startup. Supply DDL-capable Flyway credentials or configure the optional dedicated migration credentials; the application account can otherwise remain DML-scoped.

Deploy one API replica only: ball sequence allocation, simulator scheduling, WebSocket sessions, and the chat rate limiter are not coordinated across instances. Authentication and server-side roles are implemented; set `JWT_SECRET`, `ADMIN_EMAIL`, and `ADMIN_PASSWORD` in Railway. The backend is deployed on Railway and the frontend on Vercel; live 50-client WSS fanout spread (`33 ms` first-to-last across 50/50 clients) and ordered replay have been tested against Railway. Isolated local `-Pmysql-it` execution and multi-instance Redis scaling remain pending.

## Current status & Phase boundary

Implemented and verified locally (H2 / unit / UI tests):
- **M1 Auth & roles:** Spring Security stateless filter chain, `BCryptPasswordEncoder`, RFC 7519 HS256 Bearer JWT (`JwtService`, `JwtAuthenticationFilter`), `POST /api/auth/signup`, `POST /api/auth/login`, `GET /api/auth/me`, server-side `fan`/`admin` enforcement, env-driven idempotent admin bootstrap (`AdminUserInitializer`), and admin-only `POST /api/matches/{id}/simulate`.
- **M2 Live scoreboard:** transactional scoring, extras (wides/no-balls illegal, byes/leg-byes legal), overs, run rate, innings transitions, and infinite demo cycles preserving history and monotonic sequence.
- **M3 WebSocket replay:** `/ws?matchId={id}&since={seq}` ordered replay before live events, `AFTER_COMMIT` delivery, monotonic frontend merging, and REST recovery (**26 ms** measured local 50-subscriber fanout latency).
- **M4 Predictions & leaderboard:** `0-5`, `6-10`, and `11+` buckets, row-locked deadline checks, duplicate prevention, `10` exact / `3` adjacent scoring, and authenticated user attribution.
- **M5 Fan chat:** per-user **5 messages per 10 seconds** sliding window (`429` + `Retry-After`), match/parent validation prior to slot consumption, NFKC/leetspeak/repeat local moderation (`422`), optional Gemini AI moderation (`422`) with fail-open fallback, `AFTER_COMMIT` WS broadcast, and contiguous recovery cursor tracking.
- **M6 AI features:** async after-commit commentary per delivery (including extras and wickets) with numeric guardrails; Ask the Match answers `"Who is the top scorer?"` from persisted `ball_deliveries` (`SUM(runs)` off the bat, excluding extras, scoped to `cycleNumber` and `innings`, handling ties/missing data) and clearly distinguishes `GEMINI` from `FALLBACK`.
- **M7 Product quality:** landing page with sign in/sign up, `RequireAuth` route guard, simplified header (`Dashboard` + `Explore matches`), removed bottom backend health widget, responsive layouts, keyboard/screen-reader basics, lazy routes, and error boundaries.

Remaining / not executed in this workspace:
- Multi-instance Redis pub/sub hub, distributed rate limiting, and distributed simulator locking.
- Dedicated rate limiting on `/api/auth/login`, `/api/auth/signup`, and `/api/matches/{id}/ask`, plus revocation/DB re-check for stateless JWTs before expiry.
- Fresh-schema MySQL `-Pmysql-it` execution for V6/V7 (no local MySQL server available), live Gemini API key verification, and deployed 50-client WSS test.
