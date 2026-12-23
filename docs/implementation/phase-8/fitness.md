# Extension 3 — `fitness` (BE-8.20…BE-8.29)

- Status: **BE-8.20 plan done 2026-12-24; BE-8.21…BE-8.29 implemented** in worktree
  `feat/phase-8-fitness` (`./mvnw verify` green; snapshot additive only).
- Spec: `project-instruction.md` §6.5 (fitness and well-being: no medical advice, no derived health conclusions),
  §12.2, §13 (sensitive data). Shared rules: [README](README.md) §2–§4 (read first).
- Package `dev.myatlas.fitness`, table prefix `fitness_`, path prefix `/api/v1/fitness`, OpenAPI tag `Fitness`,
  Flyway **V30–V39** (uses V30–V34). Merges after hobbies.
- Allowed dependencies: `shared`, `goals`, `capacity` (`CapacityQueries.weekSummary`).

## 1. Bounded context

Fitness tracks the owner's body and training towards a fitness goal: a profile with a cadence target, metrics the
owner chooses (body weight, 5 km time, max push-ups…) with a target and a dated history of measurements, a log of
training sessions (actual time and perceived effort, O-2) and notes on products and supplements the owner uses
(information only, O-4). Plans and milestones are a goal with nodes; weekly training time is a capacity plan (O-1);
a gym membership is the baseline expense `GYM` and equipment is a finance impact (O-4). The baseline weight, height and body
measurements of §6.5 are `BODY` metrics with their first entry; the profile's onboarding height/weight is not read
or synced (O-8). Weekly training availability is the capacity availability plus a training time plan; rest days
are free text on the fitness profile.

**Sensitive data:** no field is logged, exported or shown on the dashboard (O-11). **No health inference:** no BMI,
no calorie maths, no recommendations, no "healthy range"; progress is only arithmetic on the owner's own numbers.

## 2. Tables (PLAN-DATABASE §6.3c)

Common columns as in hobbies (§2 there).

**V30 `fitness_profile`** — one row per owner (`ux_fitness_profile_owner`), `current_sessions_per_week smallint`
(0–14, the baseline as entered), `target_sessions_per_week smallint` (1–14), `self_assessed_strength smallint`
(1–5), `rest_days varchar(200)` (free text), `goal_id uuid`, `node_id uuid`, `notes varchar(4000)`, `version`.
`ck_fitness_profile_current_sessions`, `ck_fitness_profile_target_sessions`, `ck_fitness_profile_strength`, `ck_fitness_profile_node_needs_goal`.

**V31 `fitness_metric`** — `name varchar(120) not null` (`ux_fitness_metric_owner_name` on `lower(name)`),
`kind varchar(16) not null` (`BODY`, `STRENGTH`, `ENDURANCE`, `MOBILITY`, `OTHER`), `unit varchar(16) not null`
(fitness-local enum `FitnessUnit`: `KG`, `LB`, `CM`, `IN`, `PERCENT`, `REPETITIONS`, `SECONDS`, `METERS`; not the
shared `MeasurementUnit`, which is not changed), `direction varchar(16) not null` (`INCREASE`, `DECREASE`,
`MAINTAIN`), `target_value numeric(12,3)`, `target_date date`, `goal_id`, `node_id`, `notes`, `version`.
`ck_fitness_metric_kind`, `ck_fitness_metric_unit`, `ck_fitness_metric_direction`,
`ck_fitness_metric_target_value` (`>= 0`), `ck_fitness_metric_node_needs_goal`, `uq_fitness_metric_owner_id_id`
(FK target → `@NotViolable`).

**V32 `fitness_metric_entry`** — `metric_id`, `measured_on date not null`, `value numeric(12,3) not null` (`>= 0`),
`note varchar(1000)`; create/delete only. FK (`owner_id, metric_id`) → `fitness_metric` `on delete cascade`;
`ck_fitness_metric_entry_value`; index (`metric_id, measured_on desc`). Max 1000 entries per metric (`422`).

**V33 `fitness_training_session`** — `occurred_on date not null`, `kind varchar(16) not null` (`STRENGTH`,
`CARDIO`, `MOBILITY`, `SPORT`, `OTHER`), `title varchar(120) not null`, `duration_minutes integer not null`
(1–1440), `perceived_effort smallint` (1–10), `note varchar(1000)`, `version`. `ck_fitness_training_session_kind`,
`…_duration`, `…_effort`; index (`owner_id, occurred_on desc`).

**V34 `fitness_product_note`** — `name varchar(120) not null`, `kind varchar(16) not null` (`SUPPLEMENT`,
`EQUIPMENT`, `NUTRITION`, `OTHER`), `status varchar(16) not null` (`USING`, `CONSIDERING`, `STOPPED`),
`cost_amount numeric(19,4)`, `cost_currency varchar(3)` (both or neither), `cost_frequency varchar(16)` (`ONE_TIME`,
`MONTHLY`, `YEARLY`; required with a cost), `note varchar(2000)`, `version`. `ck_fitness_product_note_kind`,
`…_status`, `…_cost` (both or neither, amount `>= 0`), `…_cost_frequency`.

## 3. API (API-CONTRACT §9.12)

| Method and path | Notes |
|---|---|
| `GET`/`PUT /fitness/profile` | Singleton; `If-Match: "0"` before the first write; `GET` before any write returns empty fields with `ETag "0"` (like career) |
| `GET`/`POST /fitness/metrics` | Paged, sort `name asc`; filters `kind`, `goalId` |
| `GET`/`PUT`/`DELETE /fitness/metrics/{fitnessMetricId}` | Delete cascades entries |
| `GET /fitness/metrics/{fitnessMetricId}/entries` | Paged, sort `measuredOn desc`; filters `from`, `to` |
| `POST /fitness/metrics/{fitnessMetricId}/entries` | `200` with the metric and its new `ETag` (like career assessments) |
| `DELETE /fitness/metrics/{fitnessMetricId}/entries/{metricEntryId}` | `If-Match` = metric version |
| `GET`/`POST /fitness/sessions` | Paged, sort `occurredOn desc`; filters `from`, `to`, `kind` |
| `GET`/`PUT`/`DELETE /fitness/sessions/{trainingSessionId}` | |
| `GET`/`POST /fitness/products` | Paged, sort `name asc`; filter `status` |
| `GET`/`PUT`/`DELETE /fitness/products/{productNoteId}` | |
| `GET /fitness/week?weekOf=` | Sessions and minutes of the ISO week vs `targetSessionsPerWeek`; planned minutes on the profile's goal from `CapacityQueries`; week-level `capacityConflicts` |

Derived on `FitnessMetric`: `latest` (`{ measuredOn, value }`), `first`, `change` (`latest - first`),
`remainingToTarget` (`target - latest`, sign as is), `targetReached` (by `direction`: `INCREASE` → latest ≥
target, `DECREASE` → latest ≤ target, `MAINTAIN` → null), `entryCount`. Entries are not embedded (up to 1000);
they are read through the paged `GET …/entries`. Values are `{ "value": "…", "unit": "…" }` strings.
Logic in a pure `MetricProgressCalculator` with `MetricProgressCalculatorTest`.

Schema names: `FitnessProfile`, `FitnessProfileRequest`, `FitnessMetric`, `FitnessMetricRequest`,
`FitnessMetricEntry`, `FitnessMetricEntryRequest`, `FitnessTrainingSession`, `FitnessTrainingSessionRequest`,
`FitnessProductNote`, `FitnessProductNoteRequest`, `FitnessWeek`, `FitnessUnit`, `FitnessMeasuredValue`.

Path variables: `{fitnessMetricId}`, `{metricEntryId}`, `{trainingSessionId}`, `{productNoteId}`.

## 4. Rules

- Dates (`measuredOn`, `occurredOn`) not in the future (`400`); metric names unique per owner (`422`).
- `unit` cannot change once a metric has entries (`422`); no unit conversion.
- Goal links as README §2.3 on profile and metrics; cleanup clears them.
- Product cost is information only and never creates a finance item (O-4).
- No logging of request or response bodies; error messages never echo values.

## 5. Items

| ID | Item |
|---|---|
| BE-8.20 | Plan — done |
| BE-8.21 | V30 profile; `GET`/`PUT /fitness/profile`; goal link — done |
| BE-8.22 | V31 metrics; CRUD; goal links — done |
| BE-8.23 | V32 entries; derived progress (`MetricProgressCalculator` + unit test); unit-change rule; limit — done |
| BE-8.24 | V33 training sessions; CRUD and filters — done |
| BE-8.25 | V34 product notes; CRUD — done |
| BE-8.26 | `GoalCleanup` listeners; `GET /fitness/week` — done |
| BE-8.29 | Exit: `FitnessIT`, `FitnessConstraintsIT`, `FitnessSecurityIT`, snapshot, docs — done |

## 6. Gate 8.3

Fitness goals are goals with nodes; profile and metrics link to them; metric progress is plain arithmetic on the
owner's entries with no health inference; training sessions and products are logged; no amount reaches finance;
deleting the goal clears links; no fitness value appears in logs, exports or the dashboard. Every new endpoint is in
the snapshot with 401, owner isolation and precondition tests; constraint, modularity and layering tests are green.

## 7. Implementation notes

- "Not in the future" means not after today in UTC+14, the earliest time zone, because the owner's time zone is
  not read (`400`, `PastOrPresent`).
- Extra schema `FitnessMetricReading` (`{ measuredOn, value }`) for `first`/`latest`. `FitnessWeek` has
  `weekStart`, `weekEnd`, `targetSessionsPerWeek`, `sessionCount`, `sessionMinutes`, `targetMet`, `goalId`,
  `plannedMinutes` and `capacityConflicts` (the `CapacitySummaryConflict` items of the week).
- Spring bean names are global, so the goal-link helpers are `FitnessGoalLinks` and `FitnessGoalCleanup`.
- The profile row is created on the first `PUT` (`insert … on conflict do nothing`); `GET /fitness/profile` before
  it answers empty fields with `ETag "0"`.
