# API contract draft (atlas-backend)

- Status: **Phase 3 implemented (2026-11-28).** The endpoints of §9.1–§9.7a exist; the binding contract is the
  committed OpenAPI snapshot [`docs/api/openapi.json`](../api/openapi.json) ([§11](#11-openapi-generation-implemented-phase-3)).
  Where the implementation differs from this draft, [§11.1](#111-published-snapshot-phase-3) lists it. §9.7b–§9.9
  carry their own status; §9.10 (Career) is implemented in Phase 8; §9.11–§9.16 (extensions 2–7) are implemented
  (2026-12-23); §9.0 (session and identity) is implemented in Phase 9 part 1 (2026-12-25); §9.17 is still planned.
- Decision record: [ADR-0006](../adr/0006-rest-api-openapi-problem-details.md) (REST + OpenAPI + Problem
  Details). Authentication: [ADR-0005](../adr/0005-authentication-provider-neutral-oidc.md).
- Source: `project-instruction.md` §3, §5, §7, §11.5–§11.6, §12.4, §13.4.
- The binding contract is the generated OpenAPI document. This file explains the conventions and the endpoint
  families.
- Phase 2 alignment with the delivered frontend (2026-11-27): A-1…A-6 resolved, FQ-1…FQ-22 answered; see
  [phase-2-contract-review.md](../implementation/phase-2-contract-review.md). "(FQ-n)" marks a field or rule
  added by that review.

## 1. General conventions

| Topic | Convention |
|---|---|
| Base path | `/api/v1`. The edge proxy / ingress routes `/api/` to the backend and everything else to the frontend (same origin). |
| Format | `application/json` (UTF-8) for requests and responses; errors use `application/problem+json`. |
| JSON names | `camelCase` properties; enum values are `UPPER_SNAKE_CASE` strings; path segments are `kebab-case` plurals. |
| IDs | UUIDs (server-generated, UUIDv7 proposed; see PLAN-DATABASE) as strings. Clients never send `ownerId`. |
| Absent values | Optional properties are omitted or `null` in responses. In `PATCH`, an omitted property is unchanged and `null` clears it (JSON Merge Patch semantics, RFC 7396, `application/merge-patch+json` also accepted). |
| Unknown properties | Clients must ignore unknown response properties. The server rejects unknown request properties with `400` (catches typos and client drift early). |
| Date-only | ISO 8601 `YYYY-MM-DD` (`LocalDate`), e.g. due dates, valuation dates. |
| Planned dates with precision | `{ "date": "2027-07-01", "precision": "MONTH" }`; see [§5](#5-money-dates-and-units). |
| Instants | ISO 8601 UTC with `Z`, e.g. `"2026-11-12T09:30:00Z"` (`Instant`), for created/updated/completed timestamps and audit data. |
| Money | `{ "amount": "1000.00", "currency": "EUR" }` with `amount` as a **decimal string**; see [§5](#5-money-dates-and-units). |
| Timezone | The owner's IANA timezone (`Europe/Berlin`) is a profile preference. Date-only values are never shifted by timezone. "Today" is computed in the owner's timezone. |
| Authentication | Required for every `/api/v1/**` request: the web sends the BFF session cookie `__Host-atlas-session` plus `X-XSRF-TOKEN` on writes (Phase 9, §9.0); scripts and native send `Authorization: Bearer`. `401` unauthenticated, `403` authenticated but missing scope or CSRF token rejected. Sign-in and sign-out live under `/api/auth/**` (§9.0). |
| Ownership | Every resource belongs to the authenticated owner. A resource of another owner returns `404` (no existence leak). |

## 2. UI vocabulary mapping

The UI uses the design vocabulary; the API, code and database keep the domain names (see `atlas`
ADR-0006, UI vocabulary & domain mapping).

| UI term (design) | API / domain term | API location |
|---|---|---|
| My Atlas | Dashboard | `GET /api/v1/dashboard` |
| Destination | `Goal` | `/api/v1/goals` |
| Waypoint | `GoalNode` with `nodeType = MILESTONE` (and `CHECKPOINT`) | `/api/v1/goals/{goalId}/nodes` |
| Step | `GoalNode` with `nodeType = TASK` | `/api/v1/goals/{goalId}/nodes` |
| Connection | `GoalLink` (between goals) and `GoalNodeDependency` (within a goal) | `/goals/{goalId}/links`, `/goals/{goalId}/dependencies` |
| Journey Overview | Timeline read model | `GET /api/v1/timeline` |
| Milestone Award | `GoalReward` (`PLANNED` / `EARNED` / `REDEEMED`) | `/goals/{goalId}/reward`, `/goals/{goalId}/nodes/{nodeId}/reward` |
| Life Dimension | Ikigai area | `/api/v1/ikigai/areas` |

Canonical Life Dimension keys (stable, never renamed; labels are user-editable): `CAREER`, `FINANCE`,
`HEALTH`, `LOVE`, `PASSION`, `FRIENDSHIP`, `FAMILY`.

## 3. HTTP semantics and status codes

| Operation | Success | Notes |
|---|---|---|
| `GET` single | `200` + `ETag` | `If-None-Match` → `304` (optional optimisation) |
| `GET` collection | `200` | Paginated envelope ([§6](#6-pagination-filtering-sorting)) |
| `POST` create | `201` + `Location` + `ETag` + body | `Idempotency-Key` where listed in [§8](#8-idempotency) |
| `POST` action (`/complete`, `/archive`, ...) | `200` + resulting resource | Actions are named verbs on a resource; a repeated action on a resource already in the target state returns `200` without side effects |
| `PUT` replace (singletons: profile, baseline, reward) | `200` + body | `If-Match` required once the resource exists (a reward uses the `ETag` of its goal or node, [§7](#7-optimistic-locking)) |
| `PATCH` partial update | `200` + body | `If-Match` required |
| `DELETE` | `204` | `If-Match` required on versioned resources; semantics per resource are documented (archive vs permanent) |

Exceptions without `If-Match` (FQ-21): goal dependencies are only created or deleted, never updated, and the
server serialises them per goal; `PUT /onboarding/steps/{stepKey}` is an idempotent upsert whose payload replaces
the owning module's value as a whole.

Error status codes: `400` malformed/unknown input, `401`, `403`, `404` (also for other owners' data),
`405`, `409` state conflict (e.g. completing a locked node without override, circular dependency),
`412` stale `If-Match`, `415`, `422` semantically invalid request or idempotency-key reuse with a
different payload, `428` missing `If-Match`, `429` (later, rate limiting), `500` (no details),
`503` (not ready).

## 4. Errors: RFC 9457 Problem Details

Phase 1 already returns Problem Details for framework errors (`spring.mvc.problemdetails.enabled=true`;
verified by `AtlasApplicationIT`). Phase 3 adds one global `@RestControllerAdvice`.

```json
{
  "type": "urn:problem:atlas:validation-failed",
  "title": "Request validation failed",
  "status": 400,
  "detail": "2 fields are invalid.",
  "instance": "/api/v1/goals",
  "code": "VALIDATION_FAILED",
  "errors": [
    { "field": "title", "code": "NotBlank", "message": "must not be blank" },
    { "field": "targetDate.precision", "code": "InvalidEnum", "message": "must be one of DAY, MONTH, QUARTER, YEAR, APPROXIMATE" }
  ]
}
```

- `type` is a stable URI per error kind: `urn:problem:atlas:<kebab-case-code>` (open decision A-4). A
  resolvable documentation URL can replace it once a domain is decided. Changing `type` later is a
  breaking change, so decide before Phase 4.
- `code` is the stable machine-readable key the frontend switches on. Initial catalogue (Phase 2 review;
  new codes may be added, existing ones never change):

  | `code` | Status | When |
  |---|---|---|
  | `MALFORMED_REQUEST` | `400` | Unparseable JSON, wrong type, unknown property |
  | `VALIDATION_FAILED` | `400` | Field violations in `errors[]` |
  | `UNAUTHENTICATED` | `401` | No or invalid credentials (Phase 3, BE-3.03) |
  | `FORBIDDEN` | `403` | Authenticated but missing scope |
  | `CSRF_REJECTED` | `403` | Session request (web) that changes state without a valid `X-XSRF-TOKEN` header (Phase 9, §9.0). Without a signed-in user the answer is `401 UNAUTHENTICATED` instead |
  | `RESOURCE_NOT_FOUND` | `404` | Also for other owners' data |
  | `NODE_LOCKED` | `409` | Completing a locked node without override |
  | `NODE_HAS_CHILDREN` | `409` | Deleting a node with children without `cascade=true` |
  | `DEPENDENCY_CYCLE` | `409` | The new dependency would create a cycle |
  | `CROSS_GOAL_DEPENDENCY` | `409` | Prerequisite and dependent belong to different goals |
  | `INVALID_STATUS_TRANSITION` | `409` | For example completing a parent with open counted descendants, reopening a node that is not completed |
  | `REWARD_NOT_EARNED` | `409` | Redeeming a reward that is not `EARNED` |
  | `IDEMPOTENCY_IN_PROGRESS` | `409` | Same `Idempotency-Key` still being processed |
  | `VERSION_CONFLICT` | `412` | Stale `If-Match` |
  | `IDEMPOTENCY_KEY_REUSED` | `422` | Same key, different payload |
  | `CURRENCY_MISMATCH` | `422` | Amounts in different currencies combined |
  | `GOAL_TOO_LARGE` | `422` | Node count or depth bound exceeded (PLAN-BACKEND B-12) |
  | `BUSINESS_RULE_VIOLATED` | `422` | Other semantically invalid requests (`detail` explains) |
  | `PRECONDITION_REQUIRED` | `428` | Missing `If-Match` |
  | `INTERNAL_ERROR` | `500` | Unexpected error; carries `traceId`. Also used for errors raised before the controller, e.g. an unreachable identity provider while a bearer token is validated (the `/error` fallback renders Problem Details too) |

  Field-violation codes in `errors[].code` are the Jakarta constraint names (`NotBlank`, `NotNull`,
  `NotEmpty`, `Size`, `Range`, `Pattern`, ...) plus `InvalidEnum`, `InvalidFormat` and `Unknown` (unknown
  property). Clients show a generic message for codes they do not know.
- `detail` is a human-readable English message. User-facing text is localised in the frontend from
  `code`.
- Error bodies never contain stack traces, SQL, tokens, amounts, note text or other personal values.
  Server logs contain a correlation ID (`traceId`, from Micrometer tracing when added) that is also
  returned as the `traceId` extension member for `5xx`. Clients send no custom correlation header; the
  backend honours W3C `traceparent` once tracing is added (FQ-21).

## 5. Money, dates and units

**Money** (§7.2, §7.3, §12.4):

```json
{ "amount": "1250.00", "currency": "EUR" }
```

- `amount` is a JSON **string** containing a plain decimal (`^-?\d{1,13}(\.\d{1,4})?$`; scale per
  currency, max 4). JSON numbers are rejected. This avoids binary floating-point rounding in
  JavaScript, and the UI must not do business arithmetic anyway. User-entered amounts (income,
  expenses, savings, impacts) must be ≥ 0; the direction comes from the category. Negative values
  appear only in calculated results (e.g. net monthly cash flow).
- `currency` is an ISO 4217 alphabetic code (`EUR`). Amounts in different currencies are never added
  without an explicit exchange rate and valuation date (no FX service in the MVP); such requests
  return `422 CURRENCY_MISMATCH`.
- Recurring amounts always carry `frequency` (`ONE_TIME`, `WEEKLY`, `MONTHLY`, `QUARTERLY`, `YEARLY`,
  `CUSTOM` + `schedule`) and `effectiveFrom`/`effectiveTo`. Income carries
  `basis`: `GROSS` | `NET` | `UNKNOWN` (never assumed).

**Dates:**

- Business deadlines are date-only (`LocalDate`). Events and audit data use `Instant`.
- Planned dates with precision (§3.5, §21.7). Proposed model, see PLAN-DATABASE D-3:

  ```json
  { "date": "2027-07-01", "precision": "MONTH" }
  ```

  `precision` ∈ `DAY`, `MONTH`, `QUARTER`, `YEAR`, `APPROXIMATE`. For `MONTH`/`QUARTER`/`YEAR` the
  server normalises `date` to the first day of the period. `APPROXIMATE` keeps the given date as a best
  estimate. "Season" is not in the MVP because it depends on the hemisphere.

**Units:** measurements are `{ "value": "72.5", "unit": "KG" }` (`KG`/`LB`, `CM`/`IN`); a raw number is
never interpreted without its unit.

## 6. Pagination, filtering, sorting

Every collection endpoint is paginated from the start (§11.5), even if data volumes are small.

- Request: `?page=0&size=20&sort=targetDate,asc&sort=title,asc` (0-based page; default `size=20`,
  max `100`; sort fields are an allow-list per endpoint, unknown fields → `400`).
- Response envelope (matches Spring Data's stable `PagedModel` DTO serialisation, so no custom
  envelope code is needed):

  ```json
  {
    "content": [ { "id": "…", "title": "…" } ],
    "page": { "size": 20, "number": 0, "totalElements": 1, "totalPages": 1 }
  }
  ```

- Filters are explicit, documented query parameters per endpoint (e.g. `status=ACTIVE&status=PAUSED`,
  `area=CAREER`, `q=master`, `targetFrom=2027-01-01&targetTo=2027-12-31`). Repeating a parameter means
  OR within that parameter; different parameters combine with AND. There is no generic query language.
- Small bounded sub-collections that are always shown completely are returned unpaginated, and the
  document states it explicitly: a goal's node tree, its dependencies (plain JSON array), the seven
  areas, and the owner-wide read models `GET /timeline` (`{ "items": [...] }`), `GET /rewards` and
  `GET /connections` (plain JSON array) (revisit if a list exceeds 500 entries).

## 7. Optimistic locking

Every mutable aggregate has a `version` column (§11.5, §12.1). Two options were considered:

| Option | Pros | Cons |
|---|---|---|
| **A. `ETag` / `If-Match` (recommended)** | HTTP standard (RFC 9110); works for `PATCH`/`DELETE`/actions without a body; enables `304` caching; Spring has `ShallowEtagHeaderFilter` and `ResponseEntity.eTag()` support | Client must read the header (`HttpClient` `observe: 'response'`), plus a small amount of frontend plumbing |
| B. `version` field in request bodies | Simple for form-based clients | Non-standard; needs a body on `DELETE`/actions; easy to forget on new endpoints |

**Recommendation: A.** Responses carry a strong `ETag: "<version>"` and also include `version` as a
read-only property for display and debugging. `PUT`/`PATCH`/`DELETE` and state-changing actions on
versioned resources require `If-Match`:

- A missing header returns `428 PRECONDITION_REQUIRED`.
- A stale version returns `412 VERSION_CONFLICT` with the current `ETag`, so the client can reload and
  show a non-destructive conflict message.

There are no silent lost updates.

Concurrent writes (BE-4.3, implemented):

- Every `412` carries the resource's current `ETag`, the same value a fresh `GET` returns, so the client
  can refetch or retry without an extra round trip (`PreconditionsIT`).
- Writes to *different* nodes of one goal all increment the goal version, so two such requests can
  collide when they commit. They are not conflicts from the client's point of view. Write endpoints
  (`@RetryOnConcurrentWrite`) therefore retry a commit-time `ConcurrencyFailureException` up to four times,
  with 20–100 ms jittered backoff. A retry re-runs the `If-Match` check: a request whose version is still
  current succeeds, and a stale one gets a proper `412` with the `ETag`. With the same `If-Match`, exactly
  one of several concurrent edits wins (`ConcurrentWritesIT`).
- If the retries are exhausted under sustained contention, the response is still `412 VERSION_CONFLICT`,
  but without an `ETag`. The client should `GET` the resource and retry.

Which `ETag` a write needs (FQ-21):

| Write | `If-Match` |
|---|---|
| Goal `PATCH`, `DELETE`, `archive`, `restore`; goal reward `PUT`, `DELETE`, `redeem` | Goal `ETag` |
| Node `PATCH`, `DELETE`, `complete`, `reopen`, `unlock-condition`, `lock-override`; node reward `PUT`, `DELETE`, `redeem` | Node `ETag` |
| Note `PATCH`, `DELETE` | Note `ETag` |
| Creates (`POST` goal, node, note, dependency), dependency `DELETE`, onboarding step `PUT` | none |

Structural changes inside a goal (node create, move or delete, dependency changes, reward set or removed,
derived Waypoint status changes) also increment the **goal** version, so a goal `ETag` held across them is
stale.

## 8. Idempotency

Retries happen (mobile networks, double taps). Operations that could duplicate a **financial impact**
or a **completion record** (§13.4) accept an `Idempotency-Key` header (client-generated UUID, proposed
per the IETF `Idempotency-Key` draft):

| Endpoint | Key |
|---|---|
| `POST /api/v1/finance/goal-impacts` | **required** |
| `POST /api/v1/finance/goal-impacts/{impactId}/realize` | **required** |
| `POST /api/v1/goals` | optional (avoids duplicate goals on retry) |
| `POST /api/v1/goals/{goalId}/nodes/{nodeId}/complete` | optional; the action is also state-idempotent (completing a completed node is a no-op `200`) |

Server behaviour:

- Keys are stored per owner and endpoint with a request hash and the original response, in the owning
  module's table, for 24 hours.
- The same key with the same payload replays the original status and body.
- The same key with a different payload returns `422 IDEMPOTENCY_KEY_REUSED`.
- A request still in progress with the same key returns `409`.
- A replay returns the *original* response, including its `ETag` and `Location`, even if the resource
  has changed since. Replaying a completion after the node was reopened does not complete it again
  (`PreconditionsIT`). Clients should treat the replayed `ETag` as possibly stale.

## 9. Planned endpoint families

Phase = implementation phase from `project-instruction.md` §18. Sketches show the main fields only; the
OpenAPI document is authoritative once generated.

### 9.0 Session and identity (Phase 9 part 1, implemented BE-9.03…BE-9.07)

The web signs in through the backend (BFF; ADR-0005 §3 and its amendment of 2026-12-28,
[phase-9/bff-session.md](../implementation/phase-9/bff-session.md)). The `/api/auth/**` endpoints are browser
navigation targets, not API calls, so they are **not** in the OpenAPI document (BFF-8); `GET /api/v1/me` is.

| Method | Path | Answer |
|---|---|---|
| `GET` | `/api/auth/login[?returnTo=/path]` | `302` to Entra's sign-in page (through `/api/auth/oauth2/authorization/oidc`), or `302 <returnTo>` when already signed in. `404 RESOURCE_NOT_FOUND` when the stage has no web client and no development identity |
| `GET` | `/api/auth/signup[?returnTo=/path]` | The same with `prompt=create`, so Entra opens the sign-up form |
| `GET` | `/api/auth/login/oauth2/code/oidc` | Callback, called by Entra: `302 <returnTo>` (default `/`), or `302 /sign-in?authError=<code>`; never `401` (BFF-7) |
| `POST` | `/api/auth/logout` | Needs `X-XSRF-TOKEN`. Ends the session (idempotent) and answers `200 {"logoutUrl": "<Entra end-session URL>" \| null}`; the SPA navigates to `logoutUrl`, which returns to `/`. The URL carries `logout_hint` when the ID token has Entra's optional `login_hint` claim, so Entra signs out without asking which account. `null` without an Entra session (BFF-6) |
| `GET` | `/api/v1/me` | `200 {"displayName": "…" \| null}`: the provider's `name` claim (at most 200 characters). The first call of a new account creates its owner |

Rules:

- `returnTo` must be a relative SPA path: one leading `/`, not `//`, not `/api` or `/api/…`, no backslash,
  whitespace or control character, at most 512 characters. Anything else becomes `/`.
- `authError` codes: `access_denied` (the user cancelled at the provider) and `sign_in_failed` (anything else:
  `state` mismatch, failed token exchange, missing subject claim). The SPA shows a message on `/sign-in`.
- Cookies:

  | Cookie | Attributes | Life |
  |---|---|---|
  | `__Host-atlas-session` | `HttpOnly; Secure; SameSite=Lax; Path=/`, no `Max-Age` | Set when sign-in starts, rotated on success, removed at logout; ends after 30 minutes idle or 12 hours in total (a started sign-in after 10 minutes idle) |
  | `XSRF-TOKEN` | readable by JavaScript; `Secure` on deployed stages; `SameSite=Lax; Path=/` | Set on the first browser response, replaced after sign-in and logout |

- CSRF: on the browser chain, `POST`, `PUT`, `PATCH` and `DELETE` need the header `X-XSRF-TOKEN` with the cookie's
  value (Angular's `HttpClient` sends it). A form parameter `_csrf` is never accepted. A missing or wrong header
  gives `403 CSRF_REJECTED`, or `401 UNAUTHENTICATED` when nobody is signed in.
- A request to `/api/**` with an `Authorization` header is handled as bearer only: no CSRF, and a session cookie
  is ignored. A session that ended or cannot be read answers `401`, never a redirect; the SPA navigates to
  `/sign-in`.
- The owner is `iss` plus the configured subject claim (`oid` on Entra), so a session and a bearer token of the
  same person reach the same data.

### 9.1 Dashboard (Phase 3, step 7)

`GET /api/v1/dashboard`: read-only view model ("My Atlas"):

```json
{
  "today": "2026-11-12",
  "focus": { "goalId": "…", "nodeId": "…", "title": "…", "reason": "NEXT_AVAILABLE_NODE" },
  "summary": { "activeGoals": 2, "achievedWaypoints": 3 },
  "lifeBalance": [ { "areaKey": "CAREER", "label": "Career / Profession", "activeGoals": 2,
                     "progress": { "percent": "30.0" } } ],
  "activeGoals": [ { "id": "…", "title": "…", "primaryAreaKey": "CAREER",
                     "progress": { "percent": "40.0", "policy": "DERIVED", "countedWeight": "2", "totalWeight": "5",
                                   "excludedNodes": [ { "nodeId": "…", "title": "…" } ] },
                     "achievedWaypoints": 2,
                     "nextNode": { "id": "…", "title": "…", "nodeType": "MILESTONE", "status": "IN_PROGRESS",
                                   "availability": { "state": "AVAILABLE" },
                                   "dueDate": { "date": "2027-03-01", "precision": "MONTH" }, "progress": { "percent": "50.0" } },
                     "keyDates": [ { "nodeId": "…", "title": "Receive admission decision", "date": null } ],
                     "targetDate": { "date": "2027-07-01", "precision": "MONTH" },
                     "reward": { "description": "…", "status": "PLANNED" } } ],
  "upcomingDeadlines": [ { "goalId": "…", "nodeId": "…", "title": "…", "dueDate": { "date": "2026-12-01", "precision": "DAY" } } ],
  "inProgress": [ { "goalId": "…", "nodeId": "…", "title": "…", "nodeType": "TASK" } ],
  "moneySnapshot": { "month": "2026-11", "baselineVersion": 3,
                     "currencies": [ { "currency": "EUR",
                       "income": { "amount": "3000.00", "currency": "EUR" },
                       "expenses": { "amount": "1100.00", "currency": "EUR" },
                       "savings": { "amount": "250.00", "currency": "EUR" },
                       "goalIncome": { "amount": "0.00", "currency": "EUR" },
                       "goalCosts": { "amount": "50.00", "currency": "EUR" },
                       "net": { "amount": "1850.00", "currency": "EUR" },
                       "netAfterSavings": { "amount": "1600.00", "currency": "EUR" },
                       "planned": { "goalIncome": { "amount": "0.00", "currency": "EUR" },
                                    "goalCosts": { "amount": "400.00", "currency": "EUR" },
                                    "savings": { "amount": "0.00", "currency": "EUR" } } } ] },
  "timeCapacity": { "weekStart": "2026-11-09", "weekEnd": "2026-11-15", "availableMinutes": 600,
                    "committedMinutes": 480, "plannedMinutes": 180, "freeMinutes": 120,
                    "unplannedEstimateMinutes": 0,
                    "conflicts": [ { "type": "OVER_CAPACITY", "minutes": 60, "message": "…" } ] },
  "recentAchievements": [ { "goalId": "…", "nodeId": "…", "title": "…", "nodeType": "TASK",
                            "completedAt": "2026-11-10T18:00:00Z" } ]
}
```

`?horizonDays=30` sets the deadline horizon. Since Phase 6 (BE-6.20):

- `moneySnapshot` is the current month (in the owner's time zone) per currency, as in the projection without a
  scenario (§9.8): baseline income, expenses and savings plus `COMMITTED` impacts. `planned` lists the `PLANNED`
  and `SCENARIO` impacts of the month separately; they are not part of `net`. `null` when the month has no figures.
- `timeCapacity` is the current week (Monday to Sunday) from `GET /capacity/summary` (§9.9) with its conflicts;
  `null` without availability, commitments, plans or goal effort estimates.

Derivation rules (Phase 2 review, FQ-1…FQ-6):

- `progress` is `null` wherever there is nothing to measure (PLAN-DATABASE §8.1 rule 5); the backend never
  reports an invented `0 %`. `excludedNodes` lists skipped and cancelled nodes (FQ-5).
- An **achieved Waypoint** is a node with `nodeType` `MILESTONE` or `CHECKPOINT` and status `COMPLETED`
  (FQ-3); `summary.achievedWaypoints` counts them over active goals.
- `lifeBalance[].progress` is the weighted average of the area's active goals with measurable progress
  (primary assignment weight 1, secondary assignments their `weight`, default 1), else `null` (FQ-2).
- `nextNode` is the goal's next available node in tree order (FQ-1). `keyDates` are the goal's open
  top-level Waypoints in tree order, at most 5, with their `dueDate` or `null` (FQ-6).
- `inProgress` lists `TASK` nodes with status `IN_PROGRESS` of active goals, newest `updatedAt` first, at
  most 10 (FQ-4).

### 9.2 Profile (Phase 3, step 1)

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/v1/profile` | Profile + preferences + optional personal context |
| `PUT` | `/api/v1/profile` | Replace (requires `If-Match`) |

```json
{
  "displayName": "…",
  "preferences": { "locale": "de-DE", "timezone": "Europe/Berlin", "currency": "EUR",
                   "weekStart": "MONDAY", "measurementSystem": "METRIC", "theme": "SYSTEM" },
  "personalContext": { "height": { "value": "180", "unit": "CM" }, "weight": null, "relationshipStatus": null },
  "version": 3
}
```

`personalContext` fields are optional, and each one is explained in the UI (§6.1). Account export and
deletion (`GET /api/v1/account/export`, `DELETE /api/v1/account`) follow in Phase 9 (§12.5).

### 9.3 Onboarding (Phase 3, step 1)

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/v1/onboarding` | `{ "status": "IN_PROGRESS", "steps": [ { "key": "preferences", "status": "COMPLETED" }, … ], "completedAt": null }` |
| `PUT` | `/api/v1/onboarding/steps/{stepKey}` | Save one step: `{ "status": "COMPLETED" \| "SKIPPED", "payload": { … } \| null }`. The payload is applied by the owning module; no `If-Match` ([§3](#3-http-semantics-and-status-codes)) |
| `POST` | `/api/v1/onboarding/complete` | Mark complete (allowed with skipped optional steps) |
| `POST` | `/api/v1/onboarding/reopen` | Reopen from Settings |

Step keys (agreed in Phase 2, DB-2.2), in wizard order:

| Key | Payload | Owning module | Available |
|---|---|---|---|
| `areas` (FQ-17) | `{ "areaKeys": ["CAREER", "HEALTH"] }`: the owner's focus Life Dimensions (0–7 canonical keys; replaces the previous selection) | `ikigai` (`focused` flag) | Phase 3 |
| `preferences` | profile preferences ([§9.2](#92-profile-phase-3-step-1)) | `profile` | Phase 3 |
| `personal-context` | optional personal context | `profile` | Phase 3 |
| `financial-baseline` | the `PUT /finance/baseline` body (`FinancialBaselineRequest`, §9.8); replaces the baseline without `If-Match`; error fields start with `payload.` | `finance` | Phase 6 (BE-6.07); optional |

Overall status: `NOT_STARTED`, `IN_PROGRESS`, `COMPLETED`. Step status: `NOT_STARTED`, `COMPLETED`, `SKIPPED`.
A `SKIPPED` step leaves the owning module's data unchanged.

### 9.4 Ikigai / Life Dimensions (Phase 3, step 2)

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/v1/ikigai/areas` | The 7 areas (unpaginated, bounded) with owner settings |
| `PATCH` | `/api/v1/ikigai/areas/{areaKey}` | Rename label, recolour (`colorToken` from design tokens), reorder, hide, focus |

```json
{ "key": "CAREER", "label": "Career / Profession", "colorToken": "area-career", "sortOrder": 1, "hidden": false, "focused": true, "version": 0 }
```

`focused` marks the owner's focus Life Dimensions (set by the onboarding step `areas`, FQ-17, or by `PATCH`).
A Life Dimension "intention" is not an entity; the UI opens the goal form for the dimension (FQ-19).

### 9.5 Goals (Phase 3, steps 2–6)

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/goals` | Create (only `title` and `primaryAreaKey` required) |
| `GET` | `/api/v1/goals` | List; filters `status`, `area`, `q`, `targetFrom`, `targetTo`; sort `targetDate`, `priority`, `title`, `createdAt`, `updatedAt`. Without `status`, `ARCHIVED` goals are excluded; `status=ARCHIVED` lists them (FQ-8) |
| `GET` | `/api/v1/goals/{goalId}` | Detail incl. progress summary |
| `PATCH` | `/api/v1/goals/{goalId}` | Partial update (incl. status `DRAFT`/`ACTIVE`/`PAUSED`) |
| `POST` | `/api/v1/goals/{goalId}/archive`, `/restore` | Archive / restore (history preserved) |
| `DELETE` | `/api/v1/goals/{goalId}` | **Permanent** deletion of the goal and its subtree (A-1, resolved in Phase 2) |
| `GET` | `/api/v1/goals/{goalId}/progress` | Progress explanation (policy, weights, counted/excluded nodes) |
| `GET` | `/api/v1/goals/{goalId}/history` | Change log (paginated) |
| `GET`/`POST` | `/api/v1/goals/{goalId}/links` | Typed goal links (`SUPPORTS`, `DEPENDS_ON`, `CONFLICTS_WITH`, `AFFECTS`, `RELATED_TO`) |
| `DELETE` | `/api/v1/goals/{goalId}/links/{linkId}` | Remove link |

Goal (create request → response):

```json
{
  "title": "Master's degree",
  "outcome": "…", "description": "…",
  "primaryAreaKey": "CAREER", "secondaryAreas": [ { "areaKey": "FINANCE", "weight": "0.3" } ],
  "priority": "HIGH",
  "status": "ACTIVE",
  "startDate": { "date": "2027-01-01", "precision": "MONTH" },
  "targetDate": { "date": "2029-07-01", "precision": "QUARTER" },
  "expectedWeeklyEffortMinutes": 600,
  "progressPolicy": "DERIVED"
}
```

The response adds `id`, `progress`
(`{ "percent": "42.5", "policy": "DERIVED", "countedWeight": "17", "totalWeight": "40", "excludedNodes": [] }`,
or `null` when there is nothing to measure), `achievedWaypoints` (FQ-12), `nextAvailableNode`, `reward`,
`createdAt`, `updatedAt`, `version`. The list returns the summary `id`, `title`, `primaryAreaKey`, `status`,
`targetDate`, `progress`, `achievedWaypoints`, `nextAvailableNode`, `reward`. `progress.percent` is a decimal
string with one decimal place.

- `primaryAreaKey` is required: every goal has exactly one primary Life Dimension. `POST` without it and
  `PATCH` with `"primaryAreaKey": null` answer `400 VALIDATION_FAILED` (field code `NotNull`). Responses
  therefore never carry a `null` `primaryAreaKey` (goal) or `areaKey` (timeline, reward and waypoint items).
  Decided 2026-12-13 (BE-4.7); goals created earlier without one were given `CAREER` by migration V12.
- `priority` ∈ `LOW`/`MEDIUM`/`HIGH` or `null` (agreed in DB-2.2). Nodes have no priority (FQ-11, deferred).
- `status` ∈ `DRAFT`, `ACTIVE`, `PAUSED`, `COMPLETED`, `ARCHIVED`; `PATCH` can set only the first three.
  `archive`/`restore` handle `ARCHIVED` (restore returns to the status before archiving).
- `secondaryAreas[].weight` is optional: a decimal string with up to three decimals and
  `0 < weight ≤ 1`; otherwise `400 VALIDATION_FAILED` with field code `Range` (FQ-20).
- There is no application-date field; an application deadline is a Waypoint with a `dueDate` (FQ-7).

### 9.6 Goal nodes, dependencies, notes, rewards (Phase 3, steps 3–6)

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/v1/goals/{goalId}/nodes` | Create node (`parentId` optional = top level) |
| `GET` | `/api/v1/goals/{goalId}/tree` | Whole goal tree (unpaginated, bounded by a max node count per goal) |
| `GET` | `/api/v1/goals/{goalId}/nodes/{nodeId}` | Node detail |
| `PATCH` | `/api/v1/goals/{goalId}/nodes/{nodeId}` | Partial update, incl. `status` (`NOT_STARTED`, `IN_PROGRESS`, `SKIPPED`, `CANCELLED`), `parentId`/`sortOrder` (move) |
| `DELETE` | `/api/v1/goals/{goalId}/nodes/{nodeId}` | Delete node and subtree (`?cascade=true` required when it has children, else `409 NODE_HAS_CHILDREN`) |
| `POST` | `/api/v1/goals/{goalId}/nodes/{nodeId}/complete` | Complete (`409 NODE_LOCKED` if locked and not overridden); earns reward, recalculates unlocks |
| `POST` | `/api/v1/goals/{goalId}/nodes/{nodeId}/reopen` | Reopen a completed node: status becomes `IN_PROGRESS`; an `EARNED` reward returns to `PLANNED`, a `REDEEMED` one stays (FQ-10) |
| `GET` | `/api/v1/goals/{goalId}/nodes/{nodeId}/tree` | Focus view: node, breadcrumbs, direct children, descendant progress, lock reasons |
| `GET`/`POST` | `/api/v1/goals/{goalId}/dependencies` | List (plain JSON array, unpaginated) / add (`prerequisiteNodeId`, `dependentNodeId`); same goal only (`409 CROSS_GOAL_DEPENDENCY`), no cycles (`409 DEPENDENCY_CYCLE`) |
| `DELETE` | `/api/v1/goals/{goalId}/dependencies/{dependencyId}` | Remove |
| `PATCH` | `/api/v1/goals/{goalId}/nodes/{nodeId}/unlock-condition` | `ALL` (default) or `ANY` prerequisites |
| `POST`/`DELETE` | `/api/v1/goals/{goalId}/nodes/{nodeId}/lock-override` | Manual override with mandatory `reason` (audited) |
| `GET`/`POST` | `/api/v1/goals/{goalId}/notes` | Notes on the goal or a node. `GET` is paginated (default sort `createdAt,desc`); without `nodeId` it returns all notes of the goal, `?nodeId=` filters on the server (FQ-21) |
| `PATCH`/`DELETE` | `/api/v1/goals/{goalId}/notes/{noteId}` | Edit/delete note (`If-Match` with the note `ETag`) |
| `PUT`/`DELETE` | `/api/v1/goals/{goalId}/reward`, `/api/v1/goals/{goalId}/nodes/{nodeId}/reward` | Set/remove reward (one per goal/node; `{ "description": "…" }`; `If-Match` with the goal or node `ETag`) |
| `POST` | `…/reward/redeem` | Mark an `EARNED` reward as `REDEEMED` (else `409 REWARD_NOT_EARNED`); returns `{ "description", "status", "earnedAt", "redeemedAt" }` |

Note (FQ-9): `{ "id", "goalId", "nodeId": null, "body": "…", "format": "PLAIN", "createdAt", "updatedAt",
"version" }`. `body` holds at most 20,000 characters; `format` is `PLAIN` (default) or `MARKDOWN` (stored as text,
sanitised when rendered).

Node response sketch:

```json
{
  "id": "…", "goalId": "…", "parentId": null, "nodeType": "MILESTONE",
  "title": "Semester 1", "outcome": "…", "description": "…",
  "status": "IN_PROGRESS",
  "startDate": { "date": "2027-01-01", "precision": "MONTH" },
  "dueDate": { "date": "2027-06-30", "precision": "DAY" },
  "effortEstimateMinutes": 6000, "progressWeight": "1", "sortOrder": 0,
  "availability": { "state": "LOCKED", "reasons": [ { "prerequisiteNodeId": "…", "title": "Admission", "status": "IN_PROGRESS" } ],
                    "override": null },
  "progress": { "percent": "25.0", "policy": "DERIVED" },
  "reward": { "description": "Weekend trip", "status": "PLANNED" },
  "childCount": 4, "noteCount": 2, "version": 7
}
```

`availability.state` (`AVAILABLE`, `LOCKED`, `OVERRIDDEN`) is **derived** from dependencies and never
stored as a work status (§5.3). `noteCount` is returned in the tree (FQ-13).

**Waypoint status follows its Steps** (FQ-18, extends PLAN-DATABASE §8.1): after every write, a node with
`nodeType` `MILESTONE`/`CHECKPOINT` and counted children gets its status from them, in the same transaction:
all counted children `COMPLETED` → `COMPLETED` (earns its reward); any child `IN_PROGRESS` or `COMPLETED` →
`IN_PROGRESS`; otherwise the stored status, except that a Waypoint that is no longer complete returns to
`NOT_STARTED`. `SKIPPED`/`CANCELLED` Waypoints keep their status. The change is recorded as a system change.
`PATCH` cannot set a status that contradicts this rule (`409 INVALID_STATUS_TRANSITION`).

### 9.7 Timeline / Journey Overview (Phase 5; read model built in Phase 3)

Implemented in Phase 3 (`getTimeline`); Phase 5 adds the visualisations. The Phase 5 review (BE-5.2, 2026-12-17)
found it sufficient for the Journey timeline, its agenda and "Not placed yet" list; no calendar or chart read model
is added until a screen needs one.

`GET /api/v1/timeline?from=2026-01-01&to=2028-12-31&goalId=…&nodeType=MILESTONE`: flat list of dated
goals/nodes with precision, status, area and parent references for `vis-timeline`/calendar views.

```json
{ "items": [ { "goalId": "…", "goalTitle": "…", "nodeId": "…", "parentId": null, "nodeType": "MILESTONE",
               "title": "…", "status": "IN_PROGRESS", "areaKey": "CAREER",
               "date": { "date": "2027-03-01", "precision": "MONTH" }, "progress": { "percent": "50.0" } } ] }
```

Unpaginated ([§6](#6-pagination-filtering-sorting)). Goal items have `nodeId`/`nodeType` `null` and a goal
status. Undated items (`date: null`) are always returned for the selected goals; `from`/`to` filter dated items
only (FQ-14). `progress` is `null` when there is nothing to measure.

### 9.7a Milestone Awards (Phase 5, FQ-16)

Implemented in Phase 3 (`getRewardOverview`, schema `RewardOverview`).

`GET /api/v1/rewards`: owner-wide read model, unpaginated ([§6](#6-pagination-filtering-sorting)).

```json
{
  "summary": { "earned": 1, "planned": 2, "redeemed": 0 },
  "rewards": [ { "goalId": "…", "nodeId": null, "sourceTitle": "…", "areaKey": "CAREER", "description": "…",
                 "status": "EARNED", "earnedAt": "2026-11-10T18:00:00Z", "redeemedAt": null } ],
  "achievedWaypoints": [ { "goalId": "…", "nodeId": "…", "title": "…", "areaKey": "CAREER",
                           "completedAt": "2026-11-10T18:00:00Z", "progress": { "percent": "100.0" } } ]
}
```

### 9.7b Connections (FQ-15: associations Phase 5, possible impacts Phase 6)

Implemented in Phase 5 (BE-5.1, `getConnections`, schema `GoalConnection`), in the `dashboard` module, because
the Phase 6 impacts come from `finance`, which `goals` must not read (DOMAIN-MODULES §3).

`GET /api/v1/connections`: owner-wide read model, a plain JSON array, unpaginated ([§6](#6-pagination-filtering-sorting)).
The frontend's proposed `GoalConnection` model is the shape.

```json
[ { "id": "…:CAREER", "goalId": "…", "goalTitle": "…", "areaKey": "CAREER", "kind": "ASSOCIATION",
    "primary": true, "verified": true, "weight": null, "impact": null },
  { "id": "…:FINANCE", "goalId": "…", "goalTitle": "…", "areaKey": "FINANCE", "kind": "ASSOCIATION",
    "primary": false, "verified": true, "weight": "0.3", "impact": null } ]
```

- Non-archived goals in plan order (target date, undated last, then creation), each with its primary Life
  Dimension, then its secondary ones in canonical area order.
- `ASSOCIATION` entries come from the goal's area assignments (`goal_ikigai_area`, B-3) and are always
  `verified`. `weight` is the secondary contribution weight (FQ-20; `null` counts as 1) and `null` for the
  primary one. `id` is opaque and stable (goal and area for an association).
- `kind` is extensible (§10). Since Phase 6 (BE-6.21) each goal's financial impacts (§9.8) follow its
  associations as `POSSIBLE_IMPACT` entries on `FINANCE`, by effective date: `id` is `<goalId>:IMPACT:<impactId>`,
  `primary` is `false`, `weight` is `null`, and `verified` is `true` once the impact is `COMMITTED` or `REALIZED`.
  `impact` (schema `ConnectionImpact`) carries `impactId`, `goalId`, `title`, `category`, `state`, `money`,
  `frequency`, `effectiveFrom`, `effectiveTo` and `notes`; it is `null` for associations. Amounts only come from
  impacts the owner entered.

### 9.8 Finance (Phase 6, implemented BE-6.01…BE-6.07)

| Method | Path | Purpose |
|---|---|---|
| `GET`/`PUT` | `/api/v1/finance/baseline` | Actual baseline: income sources, recurring expenses, saving positions (each with money, frequency, effective dates, category); one versioned aggregate, `If-Match` on `PUT` (`"0"` before the first write) |
| `POST` | `/api/v1/finance/goal-impacts` | Create planned impact (`Idempotency-Key` required) |
| `GET` | `/api/v1/finance/goal-impacts` | List; filters `goalId`, `state`, `category` |
| `GET`/`PATCH`/`DELETE` | `/api/v1/finance/goal-impacts/{impactId}` | Read/edit/remove an impact (`If-Match` on `PATCH`/`DELETE`) |
| `POST` | `/api/v1/finance/goal-impacts/{impactId}/realize` | Confirm the impact became real: creates/links the actual baseline item and prevents double counting (`Idempotency-Key` and `If-Match` required) |
| `GET`/`POST` | `/api/v1/finance/scenarios` | Named scenarios (selected impacts + assumption notes) |
| `GET`/`PUT`/`DELETE` | `/api/v1/finance/scenarios/{scenarioId}` | Read/replace/delete a scenario (`If-Match` on `PUT`/`DELETE`) |
| `GET` | `/api/v1/finance/projections?scenarioId=…&from=2027-01&months=24` | Deterministic monthly projection with inputs, period and assumption set (§7.3) |
| `GET`/`POST` | `/api/v1/finance/projection-snapshots` | Store a projection with its inputs and calculation version (§12.4); list newest first, filter `scenarioId` |
| `GET`/`DELETE` | `/api/v1/finance/projection-snapshots/{snapshotId}` | Read (with the stored projection) or delete a snapshot |

Impact sketch:

```json
{
  "goalId": "…", "category": "ONE_TIME_COST",
  "money": { "amount": "1000.00", "currency": "EUR" },
  "frequency": "CUSTOM", "schedule": [ { "date": "2027-03-01", "money": { "amount": "200.00", "currency": "EUR" } } ],
  "effectiveFrom": { "date": "2027-01-01", "precision": "MONTH" }, "effectiveTo": null,
  "state": "PLANNED", "confidence": null, "notes": "…"
}
```

`category` ∈ `INCOME`, `EXPENSE`, `SAVINGS`, `ASSET`, `LIABILITY`, `DEBT_SERVICE`, `ONE_TIME_COST`.
`state` ∈ `PLANNED`, `SCENARIO`, `COMMITTED`, `REALIZED`. `confidence` is optional:
`{ "low": Money, "high": Money }` in the same currency with `low ≤ amount ≤ high` (PLAN-DATABASE §6.3).
Schedule items must use the impact's currency and are only allowed with `frequency = CUSTOM`.

Implementation notes (Phase 6):

- **Realise** (`REALIZED` is only reachable through `/realize`): `INCOME`, `EXPENSE`, `DEBT_SERVICE`, `SAVINGS`
  and `ASSET` impacts create a baseline item (or link the one in `baselineItemId`, same currency, not linked yet);
  `LIABILITY` and `ONE_TIME_COST` need none, and `CUSTOM` schedules cannot become a recurring item (`422`).
- **Projection:** `from` defaults to the current month, `months` to 12 (1–120). Without a scenario it uses the
  baseline and `COMMITTED` impacts; a scenario adds its selected `PLANNED`/`SCENARIO` impacts. Per currency and
  month: `net = income − expenses − goalCosts + goalIncome`, `netAfterSavings = net − savings`. Every input is
  listed with its per-month amounts, or with `excludedReason` (`REALIZED`, `NOT_COMMITTED`, `NOT_IN_SCENARIO`,
  `NOT_CASH_FLOW`, `OUTSIDE_PERIOD`). `calculationVersion` and `assumptions` describe the rules.
- **Snapshots** are immutable. `POST` takes `scenarioId`, `from`, `months` and an optional `label`; the latest 12
  per owner and scenario (or without one) are kept. Deleting the scenario keeps its snapshots with
  `scenarioId: null` and the copied `scenarioName`. `DELETE` needs no `If-Match`.

### 9.9 Capacity (Phase 6, implemented BE-6.10…BE-6.13)

| Method | Path | Purpose |
|---|---|---|
| `GET`/`PUT` | `/api/v1/capacity/availability` | Available hours per weekday or weekly total |
| `GET`/`POST`/`PATCH`/`DELETE` | `/api/v1/capacity/commitments[/{commitmentId}]` | Recurring/one-time personal commitments (optional) |
| `GET`/`PUT` | `/api/v1/capacity/plans/{goalId}` | Planned weekly hours for a goal/node and period |
| `GET` | `/api/v1/capacity/summary?weekOf=2026-11-09` | Planned vs available hours and explainable conflicts; nothing is auto-rescheduled |

### 9.9a Exports (Phase 7, implemented BE-7.00…BE-7.02)

Read-only data for the client-side renderers (`project-instruction.md` §14). The backend selects, filters and
labels; it does not render PNG, PDF or SVG.

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/api/v1/exports/roadmap` | `RoadmapExport`: the selected goals with their nodes at the chosen detail level |
| `GET` | `/api/v1/exports/calendar` | `CalendarExport`: key deadlines grouped by month |

- **Context.** Both responses carry `context`: `generatedAt`, `today` (in the owner's timezone), `locale`,
  `timezone`, `weekStart`, `theme` and the `areas` used (key, label, colour token), in display order.
- **Selection.** `goalId` and `areaKey` are repeatable; values of one parameter combine with OR, different
  parameters with AND. Without `goalId`, every non-archived goal is selected; a listed `goalId` is exported in any
  status. `areaKey` matches the primary or a secondary area. Unknown or other owners' IDs are ignored.
  Cancelled and skipped nodes are never exported.
- **Range.** `from` and `to` are optional dates; `from` after `to` is `400` (`InvalidRange` on `to`). A dated node is
  kept if its period overlaps the range, an undated one always. A goal is kept if its target overlaps the range,
  it has no target, or one of its dated nodes overlaps.
- **Roadmap detail level.** `detailLevel` = `OVERVIEW` (goals only), `KEY_MILESTONES` (default; milestones and
  checkpoints) or `DETAILED` (every node). `parentId` points to the nearest exported ancestor and `depth` is
  recomputed; `omittedNodeCount` counts the nodes left out. `dateSpan` covers the exported dates.
- **Privacy (opt-in).** `reward`, `notes` and `financialImpacts` are `null` unless `includeRewards`,
  `includeNotes` or `includeFinancialImpacts` is `true` (all default to `false`). Notes of a financial impact are
  included only with `includeNotes`.
- **Calendar.** Entries are goal target dates and the nodes of the `nodeType` values asked for (default
  `MILESTONE`, `CHECKPOINT`). The default range is the current month plus the next 12; with only `from` or only `to`
  the range runs 12 months from it; more than 60 months is `400` (`InvalidRange`). Every month in the range is
  listed, also when it is empty. An entry lies in the month of its latest possible day (a `QUARTER` target is due at
  the end of the quarter); `day` is set only for `DAY` and `APPROXIMATE` precision. `reward` needs
  `includeRewards`.

### 9.10 Career (Phase 8, first domain extension, implemented BE-8.01…BE-8.04)

| Method | Path | Purpose |
|---|---|---|
| `GET`/`PUT` | `/api/v1/career/profile` | Current role, target role, the goal that plans the transition (`goalId`) and notes; one versioned singleton, `If-Match` on `PUT` (`"0"` before the first write) |
| `GET`/`POST` | `/api/v1/career/skills` | Skills (name unique per owner ignoring case, optional category, target level 1–5, goal/node link); list filter `goalId`, default sort `name` |
| `GET`/`PUT`/`DELETE` | `/api/v1/career/skills/{skillId}` | Read/replace/delete a skill (`If-Match` on `PUT`/`DELETE`); `PUT` keeps the assessments; `DELETE` removes them and the skill's links from learning items |
| `POST` | `/api/v1/career/skills/{skillId}/assessments` | Record a dated self-assessment (level 1–5); answers `200` with the skill and its new `ETag` |
| `DELETE` | `/api/v1/career/skills/{skillId}/assessments/{assessmentId}` | Remove an assessment (the skill's `If-Match`) |
| `GET`/`POST` | `/api/v1/career/learning-items` | Books, courses, articles, videos, certifications, practice projects; filters `goalId`, `kind`, `status`, `skillId` |
| `GET`/`PUT`/`DELETE` | `/api/v1/career/learning-items/{itemId}` | Read/replace/delete a learning item (`If-Match` on `PUT`/`DELETE`) |

Rules:

- **Not a second goal system** (project-instruction §6.2/§18). The transition plan and learning milestones are a
  goal and its nodes; profile, skills and learning items only *link* to them (`goalId`, `nodeId`). Study hours per
  week are planned with `PUT /capacity/plans/{goalId}` (§9.9) and costs that should count are finance goal impacts
  (§9.8) on the same goal/node. A learning item's `cost` is the owner's estimate for reference only and is never
  part of a projection.
- Goal references are checked like finance: unknown or another owner's goal/node → `404`; `nodeId` without
  `goalId` → `400`; a *new* link to an archived goal → `422` (an unchanged existing link stays valid).
  Deleting a goal clears `goalId`/`nodeId`; deleting nodes clears `nodeId`. The career records stay and their
  version increases.
- `currentLevel` is the level of the latest assessment (by `assessedOn`, then entry order); `gap` is
  `max(0, targetLevel − currentLevel)` and `null` unless both are known. At most 200 assessments per skill (`422`).
- `status` defaults to `PLANNED`; `completedOn` is required for `COMPLETED` and must be `null` otherwise (`400`).
  `url` is a user-supplied `http(s)` link (max 2000) and is never fetched or generated. `skillIds` must be the
  owner's skills (`404`), without duplicates (`400`), at most 50.
- Every write is a full replacement (`PUT`); creates need neither `If-Match` nor `Idempotency-Key`. Levels and
  costs are the owner's own judgement; nothing is suggested or looked up.

### 9.11–9.16 Domain extensions 2–7 (Phase 8, planned 2026-12-23, built in parallel)

Common rules for all six (details in [phase-8](../implementation/phase-8/README.md) §2): the §9.10 goal-reference rules and
conventions apply unchanged; paths, tags and OpenAPI schema names are prefixed per module; path-variable names are
unique across the API and never `{goalId}`; extension money fields are information only. Each section is owned by
its extension's PR and filled in from its plan when it is implemented.

### 9.11 Hobbies (Phase 8, extension 2, implemented BE-8.11…BE-8.15)

Tag `Hobbies`; [plan](../implementation/phase-8/hobbies.md).

| Method | Path | Purpose |
|---|---|---|
| `GET`/`POST` | `/api/v1/hobbies` | Hobbies (name unique per owner ignoring case, priority 1–5, status `ACTIVE`/`PAUSED`/`STOPPED`, desired outcome, target level 1–5, target sessions per week 1–14, time windows, goal/node link, notes); filters `status` (repeatable) and `goalId`; default sort `priority`, then `name` (also `createdAt`, `updatedAt`) |
| `GET`/`PUT`/`DELETE` | `/api/v1/hobbies/{hobbyId}` | Read/replace/delete a hobby (`If-Match` on `PUT`/`DELETE`); `PUT` keeps assessments and sessions; `DELETE` removes them |
| `POST` | `/api/v1/hobbies/{hobbyId}/assessments` | Record a dated self-assessment (level 1–5); answers `200` with the hobby and its new `ETag` |
| `DELETE` | `/api/v1/hobbies/{hobbyId}/assessments/{hobbyAssessmentId}` | Remove an assessment (the hobby's `If-Match`) |
| `GET`/`POST` | `/api/v1/hobbies/{hobbyId}/sessions` | Practice sessions (date, minutes 1–1440, note); filters `from`/`to`; default sort `occurredOn` desc, then `createdAt` desc (also `durationMinutes`) |
| `GET`/`PUT`/`DELETE` | `/api/v1/hobbies/{hobbyId}/sessions/{practiceSessionId}` | Read/replace/delete a session (the session's own `If-Match`) |
| `GET` | `/api/v1/hobbies/week?weekOf=2026-03-04` | `HobbyWeek`: per `ACTIVE` hobby the sessions and minutes of the ISO week vs. its cadence and the capacity plan of its goal; read-only |

Rules:

- Goal references, archived goals and clean-up on `GoalDeleted`/`GoalNodesDeleted` exactly as §9.10; the hobby,
  its assessments and sessions stay. Planned weekly time is a capacity plan on the linked goal; equipment and
  course costs are finance impacts — the module stores no money and no planned minutes.
- `status` defaults to `ACTIVE`. New sessions only for `ACTIVE`/`PAUSED` hobbies (`422`); sessions of a `STOPPED`
  hobby can still be corrected or deleted.
- `currentLevel`/`lastAssessedOn` come from the latest assessment (by `assessedOn`, then entry order);
  `levelGap` = `targetLevel − currentLevel` (negative above the target), `null` unless both are known. At most 200
  assessments per hobby (`422`).
- `assessedOn` and `occurredOn` must not be in the future (`400`, code `PastOrPresent`). The module does not know
  the owner's timezone, so "today" is the latest calendar day anywhere (UTC+14). `from` after `to` is `400`
  (`InvalidRange` on `to`).
- Week: Monday–Sunday containing `weekOf` (default today, UTC); hobbies ordered by priority, then name.
  `plannedMinutes` is the sum of the week's capacity plans (goal and node level) of the hobby's goal, `0` if that
  goal has no plan this week and `null` without a goal; `capacityConflicts` are the week's conflict types from
  `GET /capacity/summary`. Nothing is written.

### 9.12 Fitness (Phase 8, extension 3, implemented BE-8.21…BE-8.26)

Tag `Fitness`; [plan](../implementation/phase-8/fitness.md). Sensitive data (project-instruction §13).

| Method | Path | Purpose |
|---|---|---|
| `GET`/`PUT` | `/api/v1/fitness/profile` | Sessions per week today (0–14) and as target (1–14), self-assessed strength (1–5), rest days, the fitness goal (`goalId`/`nodeId`) and notes; one versioned singleton, `If-Match` on `PUT` (`"0"` before the first write) |
| `GET`/`POST` | `/api/v1/fitness/metrics` | Metrics (name unique per owner ignoring case, kind, fitness-local `unit`, `direction`, optional target value/date, goal/node link) with their derived progress; filters `kind`, `goalId`, default sort `name` |
| `GET`/`PUT`/`DELETE` | `/api/v1/fitness/metrics/{fitnessMetricId}` | Read/replace/delete a metric (`If-Match` on `PUT`/`DELETE`); `PUT` keeps the entries; `DELETE` removes them |
| `GET` | `/api/v1/fitness/metrics/{fitnessMetricId}/entries` | The metric's entries, paged; filters `from`, `to`; default sort `measuredOn desc, createdAt desc` |
| `POST` | `/api/v1/fitness/metrics/{fitnessMetricId}/entries` | Record a dated value in the metric's unit; answers `200` with the metric and its new `ETag` |
| `DELETE` | `/api/v1/fitness/metrics/{fitnessMetricId}/entries/{metricEntryId}` | Remove an entry (the metric's `If-Match`) |
| `GET`/`POST` | `/api/v1/fitness/sessions` | Training sessions (date, kind, title, 1–1440 minutes, perceived effort 1–10); filters `from`, `to`, `kind`; default sort `occurredOn desc` |
| `GET`/`PUT`/`DELETE` | `/api/v1/fitness/sessions/{trainingSessionId}` | Read/replace/delete a session (`If-Match` on `PUT`/`DELETE`) |
| `GET`/`POST` | `/api/v1/fitness/products` | Supplement, equipment and nutrition notes with status and optional cost; filter `status`; default sort `name` |
| `GET`/`PUT`/`DELETE` | `/api/v1/fitness/products/{productNoteId}` | Read/replace/delete a product note (`If-Match` on `PUT`/`DELETE`) |
| `GET` | `/api/v1/fitness/week?weekOf=` | `FitnessWeek`: sessions and minutes of the ISO week (Monday–Sunday) containing `weekOf` (default today in UTC) against `targetSessionsPerWeek`, the minutes planned in capacity for the profile's goal, and the week's capacity conflicts |

Rules:

- **No health inference** (project-instruction §6.5): no BMI, calories, recommendations or "healthy ranges". Body
  weight, height and measurements are `BODY` metrics; the onboarding height/weight in the profile module is not
  read. Fitness goals and milestones are goals and nodes; time per week is planned with
  `PUT /capacity/plans/{goalId}` (§9.9).
- Goal references on the profile and metrics follow §9.10 (`404`/`400`/`422`); deleting a goal clears
  `goalId`/`nodeId`, deleting nodes clears `nodeId`, and the version increases.
- Values are decimal strings with at most 3 decimals and are never negative on input; they travel as
  `FitnessMeasuredValue` `{ "value": "72.5", "unit": "KG" }`. Units are never converted, so `unit` cannot change
  once a metric has entries (`422`). At most 1000 entries per metric (`422`). Adding or deleting an entry increases
  the metric's version.
- Derived on `FitnessMetric`: `first` and `latest` (`{ measuredOn, value }`, by date then entry order), `change`
  (`latest − first`), `remainingToTarget` (`target − latest`, sign as is), `targetReached` (`INCREASE`: latest ≥
  target, `DECREASE`: latest ≤ target, `null` for `MAINTAIN`, without a target or without entries) and
  `entryCount`. Entries are read through their own page, not embedded.
- `measuredOn` and `occurredOn` must not be in the future, i.e. not after today in UTC+14 (`400`, `PastOrPresent`).
  `from` after `to` → `400` (`to`, `InvalidRange`).
- A product's `status` defaults to `USING`; `costFrequency` is required with a `cost` and must be `null` without
  one (`400`). The cost is information only and never creates a finance item (O-4).
- `GET /fitness/week`: `plannedMinutes` is the sum of the capacity plan entries of the profile's goal in effect in
  the week (`0` if none or the goal is not active, `null` without a goal); `targetMet` is
  `sessionCount ≥ targetSessionsPerWeek` (`null` without a target); `capacityConflicts` are the week's conflicts of
  `GET /capacity/summary`.

### 9.13 Freelance (Phase 8, extension 4, implemented BE-8.31…BE-8.36)

| Method | Path | Purpose |
|---|---|---|
| `GET`/`PUT` | `/api/v1/freelance/profile` | Target monthly side income and date, desired project count (1–100) and types, the side-business goal/node (`goalId`, `nodeId`) and notes; one versioned singleton, `If-Match` on `PUT` (`"0"` before the first write) |
| `GET`/`POST` | `/api/v1/freelance/projects` | Projects (name, client label, kind, stage, closing date, estimated value, expected dates, goal/node link, notes, `incomeImpactIds`); filters `stage` (repeatable), `goalId`; default sort `stage` in pipeline order, then `name` |
| `GET`/`PUT`/`DELETE` | `/api/v1/freelance/projects/{freelanceProjectId}` | Read/replace/delete a project (`If-Match` on `PUT`/`DELETE`); `DELETE` removes its time entries and income links |
| `GET`/`POST` | `/api/v1/freelance/projects/{freelanceProjectId}/time-entries` | Time logged on a project (`occurredOn`, `durationMinutes` 1–1440, note); filters `from`, `to`; default sort `occurredOn` descending |
| `GET`/`PUT`/`DELETE` | `/api/v1/freelance/projects/{freelanceProjectId}/time-entries/{timeEntryId}` | Read/replace/delete a time entry (`If-Match` on `PUT`/`DELETE`) |
| `GET` | `/api/v1/freelance/summary?from=&to=` | Read model for a period (default: the current calendar month): target, projects per stage, active vs desired count, minutes per project, expected and realised income per project, unassigned income, monthly totals per currency |

Rules:

- **Money that counts stays in finance** ([phase-8](../implementation/phase-8/README.md) O-5). Current side income
  is the finance baseline income with `kind = FREELANCE`; a project's expected income is a finance `INCOME` goal
  impact (`PLANNED`, `SCENARIO`, `COMMITTED`) and actual income is that impact after `/realize` (`REALIZED`).
  Freelance stores only the links (`incomeImpactIds`) and never writes finance. `estimatedValue` is the owner's
  estimate for reference only and is never summed.
- Goal references follow §9.10: unknown or another owner's goal/node → `404`; `nodeId` without `goalId` → `400`;
  a new link to an archived goal → `422`. Deleting a goal clears `goalId`/`nodeId` of the profile and projects;
  deleting nodes clears `nodeId`; their version increases.
- `stage` defaults to `LEAD` (`LEAD`, `PROPOSED`, `ACTIVE`, `PAUSED`, `COMPLETED`, `LOST`). `closedOn` is required
  for `COMPLETED` and `LOST`, must be `null` otherwise and not be in the future (`400`); `expectedEnd` not before
  `expectedStart` (`400`).
- `incomeImpactIds` (full replacement, `null` = none, at most 50, no duplicates → `400`): every id must be one of
  the owner's finance goal impacts (`404`), of category `INCOME` (`422`) and not linked to another project (`422`).
  Finance publishes no deletion event: a link whose impact was deleted is left out of `incomeImpactIds` and dropped
  on the project's next write.
- Projects derive `minutesLogged` (all time) and `lastWorkedOn`. Time entries are refused on `LOST` projects
  (`422`) and for future days (`400`); `from` after `to` → `400`.
- Summary: `projects` are the open ones plus closed ones with time or income in the period, in pipeline order;
  each project lists its linked `INCOME` impacts as finance returns them, split into `expected` and `realised`;
  `unassignedIncome` are `INCOME` impacts of the profile's goal that no project links. Each impact appears once.
  `expectedMonthly`/`realisedMonthly` sum, per currency, the `MONTHLY` impacts that apply to a day of the period;
  other frequencies are listed only. Amounts are never converted between currencies.

### 9.14 Property (Phase 8, extension 5, implemented BE-8.41…BE-8.44)

| Method | Path | Purpose |
|---|---|---|
| `GET`/`POST` | `/api/v1/property/candidates` | Candidate properties (`PropertyCandidate`); filters `stage` (repeatable) and `goalId`, default sort `updatedAt desc`; sortable by `title`, `stage`, `createdAt`, `updatedAt`, `purchasePrice` |
| `GET`/`PUT`/`DELETE` | `/api/v1/property/candidates/{propertyCandidateId}` | Read/replace/delete a candidate (`If-Match` on `PUT`/`DELETE`); the body embeds `costItems[]` and `financingOptions[]`, replaced with the candidate; `DELETE` removes them |
| `GET` | `/api/v1/property/candidates/{propertyCandidateId}/evaluation?financingOptionId=` | `PropertyEvaluation`: deterministic, documented key figures; default option = the selected one, or none |

Rules:

- **Information only.** Every amount is the owner's own assumption in the candidate's `currency` (ISO 4217; the
  number of decimals is limited by the currency, `Scale`), dated by `estimateDate`. Nothing is looked up, suggested
  or taxed, and no stage (`IDEA`, `RESEARCHING`, `VIEWED`, `OFFER_MADE`, `PURCHASED`, `RENTED_OUT`, `REJECTED`;
  changes are free) creates finance data; money that should count is a finance goal impact (§9.8) on the linked goal.
- Goal references follow §9.10 (`404` for unknown or another owner's goal/node, `nodeId` needs `goalId`, a new link
  to an archived goal is `422`); deleting the goal or nodes clears `goalId`/`nodeId` and increases the version.
- **Children.** A cost item (`ONE_TIME`, `MONTHLY`, `YEARLY`; amount ≥ 0) or financing option (`principal` > 0,
  `annualInterestPercent` 0–30 with ≤ 3 decimals, `termMonths` 1–600, `ANNUITY` or `INTEREST_ONLY`) with an `id`
  updates that entry, one without is added, left-out entries are removed; an unknown `id` is `400` (`Unknown`), a
  repeated one `400` (`Duplicate`). Errors carry the list path (`costItems[2].amount`). More than 50 cost items or
  10 financing options is `422`; more than one `selected` option is `400` (`SingleSelection`). The candidate's
  version increases once per write and is the only `ETag`.
- **Evaluation** (`calculationVersion` `"1"`, decimal strings rounded half-even to 2 places at the end only):
  `acquisitionCost` = price + one-time costs; `equity` = acquisition cost − principal; `monthlyPayment` = annuity
  `P·r/(1−(1+r)^−n)` with `r` = annual/12/100 (`P/n` at 0 %) or interest only `P·r`, `0` without an option;
  `monthlyOperatingCost` = monthly + yearly/12; `effectiveMonthlyRent` = rent × (1 − vacancy/100);
  `monthlyCashFlowBeforeTax`, `grossYieldPercent` (rent × 12 / price) and `netYieldBeforeFinancingPercent`
  ((effective rent − operating cost) × 12 / acquisition cost). A value whose input is missing is `null` and the
  input is listed in `missingInputs`. `inputs` echoes what was used and `disclaimer` is a fixed text (owner's
  assumptions, not advice, before tax). An unknown `financingOptionId` is `404`.

### 9.15 Relationship (Phase 8, extension 6, implemented BE-8.51…BE-8.52)

| Method | Path | Purpose |
|---|---|---|
| `GET`/`POST` | `/api/v1/relationship/living-plans` | Living plans (title, current and target arrangement, target date, status, goal/node link, notes, `requirements[]`); filters `status` (repeatable), `goalId`; default sort `updatedAt desc` |
| `GET`/`PUT`/`DELETE` | `/api/v1/relationship/living-plans/{livingPlanId}` | Read/replace/delete a plan (`If-Match` on `PUT`/`DELETE`); `PUT` replaces the requirements in the given order; `DELETE` removes them |
| `GET` | `/api/v1/relationship/living-plans/{livingPlanId}/impacts` | The finance impacts of the plan's goal (`RelationshipPlanImpact[]`, all categories and states, by effective date); empty without a goal; read only |

Rules:

- Private and optional: no partner profiles, contacts or data about other people, only the owner's own text. The
  data is never logged, exported or shown on the dashboard.
- `currentArrangement` and `targetArrangement` (`LIVING_ALONE`, `WITH_PARTNER`, `WITH_FAMILY`, `SHARED_FLAT`,
  `OTHER`) must differ unless either is `OTHER` (`400`, field `targetArrangement`). `status` (`EXPLORING`,
  `PLANNED`, `IN_PROGRESS`, `DONE`, `DROPPED`) defaults to `EXPLORING`. `targetDate` precision is `DAY`, `MONTH`,
  `QUARTER` or `YEAR` (`APPROXIMATE` → `400`).
- Requirements: `text` (≤ 300, not blank), `category` (`HOUSING`, `FINANCIAL`, `PRACTICAL`, `AGREEMENT`, `OTHER`),
  `met` (default `false`); validated with field paths (`requirements[1].text`); more than 50 → `422`. Derived:
  `requirementsMet`, `requirementsTotal`.
- Goal references as §9.10. Steps are nodes of the linked goal; moving costs, deposit and rent are finance goal
  impacts (§9.8) on that goal (phase-8 O-6). There is no write path into finance.

### 9.16 Trading learning (Phase 8, extension 7, implemented BE-8.61…BE-8.66)

| Method | Path | Purpose |
|---|---|---|
| `GET`/`POST` | `/api/v1/trading/topics` | Study topics (name unique per owner ignoring case, `area`, `status` default `TO_LEARN`, optional self-assessed level 1–5, goal/node link, `studyMinutes` summed from the journal); filters `status`, `area` (repeatable), `goalId`; default sort `area, name` |
| `GET`/`PUT`/`DELETE` | `/api/v1/trading/topics/{tradingTopicId}` | Read/replace/delete a topic (`If-Match` on `PUT`/`DELETE`); deleting keeps journal entries and trades and clears their `tradingTopicId` |
| `GET`/`POST` | `/api/v1/trading/journal` | Journal entries (`STUDY`, `REFLECTION`, `RULE_CHANGE`, `OTHER`; optional `studyMinutes` 1–1440, optional topic); filters `from`, `to`, `kind` (repeatable), `tradingTopicId`; default sort `occurredOn desc` |
| `GET`/`PUT`/`DELETE` | `/api/v1/trading/journal/{journalEntryId}` | Read/replace/delete an entry |
| `GET`/`POST` | `/api/v1/trading/trades` | Paper (default) or real trades as entered by the owner, with derived `open`, `result`, `resultPercent`, `initialRisk`, `rMultiple`; filters `mode`, `open`, `from`, `to` (on `openedOn`); default sort `openedOn desc` |
| `GET` | `/api/v1/trading/trades/summary` | Per-currency statistics of closed trades (`mode` default `PAPER`, `from`/`to` on `openedOn`) with a fixed `disclaimer` |
| `GET`/`PUT`/`DELETE` | `/api/v1/trading/trades/{paperTradeId}` | Read/replace/delete a trade |
| `GET`/`POST` | `/api/v1/trading/risk-reviews` | Periodic risk reviews (`reviewedOn`, period, `rulesFollowed`, optional `maxRiskPerTradePercent` 0–100); default sort `reviewedOn desc` |
| `GET`/`PUT`/`DELETE` | `/api/v1/trading/risk-reviews/{riskReviewId}` | Read/replace/delete a review |

Rules:

- **Learning and journalling only** (project-instruction §6.7): no signals, market data, automated trading,
  leverage or advice. Trade results are information only and never become finance impacts; trading capital is
  planned as a finance goal impact (§9.8) by the owner.
- Goal references on topics are checked as in career (§9.10): unknown or another owner's goal/node → `404`,
  `nodeId` without `goalId` → `400`, a new link to an archived goal → `422`; deleting a goal or nodes clears the
  link and increases the topic's version. An unknown or another owner's `tradingTopicId` → `404`.
- Dates (`occurredOn`, `openedOn`, `closedOn`, `reviewedOn`, the review period) must not be in the future
  (`PastOrPresent`, today at UTC+14). List ranges with `to < from` → `400` (`InvalidRange`).
- A trade is closed when `closedOn` and `exitPrice` are both set; one without the other → `400` (`NotNull` on the
  missing field); `closedOn < openedOn` → `400`. A stop must be below the entry for `LONG` and above it for
  `SHORT` (`400`, `InvalidRange`). Prices and quantity are positive decimal strings (13 integer, 6 fraction
  digits); `fees` ≥ 0 (4 fraction digits); `currency` is ISO 4217.
- `result = (exit − entry) × quantity × (±1 for LONG/SHORT) − fees`, `resultPercent = result / (entry × quantity)
  × 100`, `initialRisk = |entry − stop| × quantity`, `rMultiple = result / initialRisk`; amounts at scale 4 shown
  as money, ratios at 2 decimals, `HALF_EVEN`. The summary groups by currency (alphabetical): closed and open
  counts, wins (`result > 0`), losses (`result < 0`), win rate, total and average result, and the average
  R-multiple of closed trades with a stop. More than 10,000 matching trades → `422`.

### 9.17 Later families (not planned in detail yet)

`/api/v1/account` (export/delete, Phase 9), `/api/v1/ai/suggestions` (Phase 11; dry-run, review, apply through normal use
cases).

## 10. Versioning and compatibility

- **Compatible (stays `v1`):** new endpoints; new optional request properties; new response properties;
  new enum values, only if the enum is documented as extensible. Clients must treat unknown values as
  "other".
- **Breaking:**
  - removing or renaming a property or endpoint;
  - changing a type, format or meaning;
  - making optional input required;
  - tightening validation of previously accepted input;
  - changing error `code` values.
- A breaking change needs either `/api/v2` for the affected resources (v1 kept until no supported
  client uses it; installed mobile apps count) or an expand/contract plan documented in the PR. Both
  require the OpenAPI snapshot diff to be reviewed.
- Deprecation: mark it in OpenAPI (`deprecated: true`), send `Deprecation`/`Sunset` response headers,
  and record it in this document.

## 11. OpenAPI generation (implemented, Phase 3)

- Code-first with springdoc-openapi (`springdoc-openapi-starter-webmvc-api`, Apache-2.0). Spike BE-2.3
  (2026-11-27): **3.2.1** works with Spring Boot 4.2.0 and Jackson 3.1.8 and produces OpenAPI 3.1.0. The
  snapshot must be made reproducible and accurate (findings S-3…S-5 in
  [phase-2-contract-review.md §4](../implementation/phase-2-contract-review.md#4-spike-be-23-springdoc-3x-and-jwt-audiences)):
  - `BigDecimal` is documented as `number` by default although it is serialised as a string; a global
    schema replacement documents it as `string` with a decimal `pattern`.
  - An `OpenAPI` bean fixes title, version and `servers: [{ "url": "/" }]` (the default contains the random
    test port), and `springdoc.default-produces-media-type=application/json` replaces `*/*`.
  - Required properties, the bearer security scheme and the `ETag`/`If-Match` headers are added by
    annotations or customisers.
- An integration test fetches `/v3/api-docs` and writes `target/openapi/openapi.json`. A committed
  snapshot `docs/api/openapi.json` must match it (the test fails with a diff otherwise), so every
  contract change is visible in review.
- CI uploads the document as an artifact. `openapi-publish.yml` (BE-4.1) publishes versioned documents and runs
  a breaking-change check with [oasdiff](https://github.com/oasdiff/oasdiff) (Apache-2.0, OpenAPI 3.1 support,
  release binary pinned by SHA-256), see §11.2.
- `/v3/api-docs` is enabled for `local` only. There is no Swagger UI in test/prod.
- The frontend (`atlas`) generates TypeScript types/client from the published document; drift checks
  live in its CI.

Implemented in BE-3.05 and published in BE-3.82: `OpenApiSnapshotIT` compares `/v3/api-docs` with
[`docs/api/openapi.json`](../api/openapi.json) (refresh with `./mvnw verify -Dopenapi.update=true`), and
`backend-ci` uploads the snapshot as the artifact `backend-openapi`. `/v3/api-docs` is enabled in `local` and
tests (`springdoc.api-docs.enabled`); the deployed stages (`test`, `prod`) keep it off.

### 11.1 Published snapshot (Phase 3)

The snapshot (OpenAPI 3.1.0, 34 paths, operation IDs stable) was reviewed on 2026-11-28 against the hand-written
wire types in `atlas` (`core/data-access/http/api-types.ts`, `core/models`), which F3-5 replaces:

- **Request bodies** match (`GoalCreateRequest`/`GoalPatch`, `NodeCreateRequest`, `DependencyRequest`,
  `NoteCreateRequest`/`NotePatch`, `RewardRequest`, `OnboardingStepRequest`).
- **Responses** contain every field the frontend models read. Additional backend fields: `Goal`
  (`achievedWaypoints`, `archivedAt`, `completedAt`, `manualProgressPercent`, `progressPolicy`), `GoalNode`
  (`completedAt`, `createdAt`, `effortEstimateMinutes`, `manualProgressPercent`, `noteCount`, `progressPolicy`,
  `unlockCondition`, `updatedAt`), `GoalTree.goalVersion`, `GoalDependency.createdAt`.
- **Schema names** differ in one place: `RewardOverview` (frontend `Awards`).
- **Nullability:** `primaryAreaKey` (goal) and `areaKey` (timeline and reward items) were nullable for goals
  created without an area. Since BE-4.7 (2026-12-13) `primaryAreaKey` is required and both are non-null, as the
  frontend types them. Nullable references render as `anyOf: [{ $ref }, { type: "null" }]` (OpenAPI 3.1).
- `GET …/dependencies` and `GET …/links` return plain arrays; notes and goals are paged (§6).
  `GET /connections` (Phase 5, BE-5.1) returns a plain array (§9.7b). Phase 6 brought the snapshot to 49 paths
  (finance and capacity, §9.8–§9.9).

Differences from the draft in §9, decided during implementation:

| Area | Implementation |
|---|---|
| Security | No scope check yet; the owner scope arrives with the identity provider (ADR-0005 §2). Every other owner's goal resource answers `404` (`SecurityIT`). Phase 9 added the web session next to the bearer token (§9.0); `/api/auth/**` is not in the snapshot, `GET /api/v1/me` is. |
| `If-Match` | Operations where `If-Match` is optional (create-or-replace on first write) still document `412`/`428`. |
| Onboarding | `PUT /onboarding/steps/{stepKey}` with `status: COMPLETED` and `payload: null` confirms the stored data. |
| Ikigai | `sortOrder` is 1-based. |
| Goals | `primaryAreaKey` is required on create and cannot be cleared (BE-4.7, a breaking change under §10: the only client, `atlas` web, always sends it and its form requires it; no native client exists before Phase 10, so `v1` keeps the rule without `/api/v2`). `PATCH` on an archived goal is allowed. `targetFrom`/`targetTo` compare the stored (normalised period-start) target date. There is no goal-completion command yet, so a goal-level reward stays `PLANNED`; node rewards are earned on node completion. `GoalRestored` is published on restore (DOMAIN-MODULES §4). |
| Nodes | `DELETE …/lock-override` answers `200` with the node instead of `204`. |
| Dependencies, links | A duplicate `POST` answers `200` with the existing resource instead of `409`. |
| Notes | Creating, editing or deleting a note does not change the goal's version/`ETag`. |
| Rewards | No `GET …/reward`; the reward state is embedded in `Goal`/`GoalNode` and in `GET /rewards`. `GET /rewards` excludes archived goals. |
| Timeline | Without `goalId`, archived goals are excluded; with `goalId`, that goal is returned in any status and an unknown id gives an empty list. A `nodeType` filter removes goal items. A node's `date` is its `dueDate`. `from` after `to` → `400` (`to`, `InvalidRange`). |
| Dashboard | `horizonDays` (1–365, default 30) bounds `upcomingDeadlines`, which lists open nodes of active goals and is not capped. `lifeBalance` omits hidden areas. `moneySnapshot` and `timeCapacity` are filled since Phase 6 (§9.1). |
| Phase 6 placeholders | Dashboard `moneySnapshot`/`timeCapacity` and Connections `impact` were published as `type: null` ("null until Phase 6"); BE-6.20/BE-6.21 changed them to `anyOf: [object, null]`. oasdiff reports this as breaking (a new `anyOf` subschema in a response), so the PR is labelled `api-breaking-change`. `v1` keeps it without `/api/v2`: the fields are still nullable, the contract announced them since Phase 3/5 (§9.1, §9.7b), the only client, `atlas` web, already treats them as optional objects, and no native client exists before Phase 10. |
| Finance | Phase 6: see the implementation notes in §9.8. Another owner's impact, scenario or snapshot answers `404` (`SecurityIT`). |
| Career | Phase 8: see the rules in §9.10. Another owner's skill, assessment or learning item, and references to another owner's goal or skill, answer `404` (`CareerSecurityIT`). |
| Hobbies | Phase 8, implemented: §9.11. Owner isolation in `HobbiesSecurityIT`. |
| Fitness | Phase 8, planned: §9.12. Owner isolation in `FitnessSecurityIT`. |
| Freelance | Phase 8: see the rules in §9.13. Another owner's project or time entry, and references to another owner's goal or finance impact, answer `404`; the summary only reads the owner's data (`FreelanceSecurityIT`). |
| Property | Phase 8: see the rules in §9.14. Another owner's candidate (with its evaluation) and references to another owner's goal answer `404` (`PropertySecurityIT`). |
| Relationship | Phase 8, planned: §9.15. Owner isolation in `RelationshipSecurityIT`. |
| Trading learning | Phase 8: see the rules in §9.16. Another owner's topic, journal entry, trade or risk review, and references to another owner's goal or topic, answer `404` (`TradingLearningSecurityIT`). |

### 11.2 Publishing and breaking-change check (Phase 4, BE-4.1)

[`.github/workflows/openapi-publish.yml`](../../.github/workflows/openapi-publish.yml) works on the committed
snapshot, which `OpenApiSnapshotIT` keeps equal to the served document:

- **Pull requests:** `oasdiff breaking` compares the snapshot with the one on the base commit
  ([`.github/scripts/openapi-diff.sh`](../../.github/scripts/openapi-diff.sh)) and fails on any change oasdiff
  rates `ERR` (removed endpoint or property, new required input, changed type, …; §10). A PR that implements a
  breaking change through `/api/v2` or a documented expand/contract plan carries the label `api-breaking-change`;
  the findings then become warnings. The changelog of every PR is written to the job summary. The job runs on
  every PR (no path filter), so it can be made a required check.
- **Main:** every build uploads the artifact `openapi-v1-<commit, 12 characters>` (90 days) with `openapi.json`,
  `changelog.md` (against the previous main commit) and `metadata.json` (API version, commit, date, run id).
  Download it with `gh run download --repo hsnrzv/atlas-microservices --pattern 'openapi-v1-*'`.
- The snapshot must load in oasdiff, so every `$ref` must resolve (`OpenApiSnapshotIT` checks it; the
  `Problem` schema was missing until BE-4.1).
- Run the check locally with oasdiff installed: `.github/scripts/openapi-diff.sh origin/main`.

## 12. Non-API endpoints (Phase 1, implemented)

| Path | Response | Use |
|---|---|---|
| `GET /actuator/health` | `200 {"status":"UP","groups":["liveness","readiness"]}` (no details) | Container health check |
| `GET /actuator/health/liveness` | `200 {"status":"UP"}` | Kubernetes liveness probe |
| `GET /actuator/health/readiness` | `200 {"status":"UP"}` (`503` when not ready, e.g. during shutdown) | Kubernetes readiness/startup probe |
| `GET /actuator/info` | build info (artifact, version, name, group) | Diagnostics |

All other actuator endpoints return `404`. These four are public, and so are the sign-in endpoints under
`/api/auth/**` (§9.0) and `/v3/api-docs`. Everything else is authenticated.

## 13. CORS

- Web (production and the local full stack) is same-origin behind the edge proxy/ingress, so no CORS
  configuration is needed. The session and `XSRF-TOKEN` cookies (§9.0) depend on it: the `__Host-` cookie has no
  `Domain`, and `SameSite=Lax` keeps it off cross-site requests except top-level navigations such as the sign-in
  callback.
- The Angular dev server proxies `/api` to `http://localhost:8080`, so no CORS is needed there either.
- Capacitor apps run in a WebView with their own origin (`capacitor://localhost` on iOS,
  `https://localhost` on Android by default; to verify for Capacitor 8). Either an explicit CORS
  allow-list for exactly those origins (bearer tokens, no cookies) or the native HTTP plugin is needed.
  This is decided in Phase 10 together with the `atlas` mobile auth decision (ADR-0005).

## 14. Open decisions (API)

All six were resolved on 2026-11-27 in the Phase 2 review
([phase-2-contract-review.md §1](../implementation/phase-2-contract-review.md#1-api-decisions-a-1a-6)): the
recommended default is adopted in each case. Changing one after Phase 4 is a breaking change ([§10](#10-versioning-and-compatibility)).

| ID | Decision | Resolution | Trade-offs |
|---|---|---|---|
| A-1 | `DELETE /goals/{id}`: archive or permanent? | **Resolved:** explicit `archive`/`restore` actions, and `DELETE` = permanent deletion (with `If-Match`; UI confirms) | Matches acceptance criterion "archive and delete" (§20.3) and data minimisation. Mistakes are irreversible, so the UI needs a confirmation step. |
| A-2 | Optimistic locking style | **Resolved:** `ETag`/`If-Match` (§7) | Standard, works without bodies; slightly more client plumbing than a body `version`. |
| A-3 | Money `amount` as string or number | **Resolved:** string | Exact decimal; clients must parse for display (Angular `Intl.NumberFormat` handles strings). |
| A-4 | Problem `type` URI base | **Resolved:** `urn:problem:atlas:<kebab-case-code>` until a domain is decided | A resolvable URL could host documentation but needs a domain. |
| A-5 | Pagination envelope | **Resolved:** Spring Data `PagedModel` shape (`content` + `page`) | No custom code; tied to a framework convention (stable since Spring Data 3.3). |
| A-6 | OpenAPI approach | **Resolved:** code-first + committed snapshot (ADR-0006); springdoc 3.2.1 verified by spike BE-2.3 | Simple for one developer; contract-first would give stricter review but more tooling. |
