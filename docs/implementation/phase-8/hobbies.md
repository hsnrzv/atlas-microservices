# Extension 2 — `hobbies` (BE-8.10…BE-8.19)

- Status: **implemented and merged 2026-12-23** (BE-8.10…BE-8.19, PR #38); Gate 8.2 met for the backend. API in
  API-CONTRACT §9.11, tables in PLAN-DATABASE §6.3b.
- Spec: `project-instruction.md` §6.8 (hobbies and skills), §12.2 (future `hobby`, `hobby_level_assessment`,
  `hobby_practice_session`), §13. Shared rules: [README](README.md) §2–§4 (read first).
- Package `dev.myatlas.hobbies`, table prefix `hobby_`, path prefix `/api/v1/hobbies`, OpenAPI tag `Hobbies`,
  Flyway **V80–V82**: planned as V23–V29, renumbered because fitness (V30–V34) and freelance (V40–V43) merged
  first and Flyway runs without `outOfOrder` (README §3).
- Allowed dependencies: `shared`, `goals` (`GoalQueries`, `GoalDeleted`, `GoalNodesDeleted`), `capacity`
  (`CapacityQueries.weekSummary`).

## 1. Bounded context

A hobby is something the owner wants to practise and improve (guitar, chess, photography). The module keeps what
is specific to a hobby: its priority, status, desired outcome and target level, the owner's dated self-assessments
of the current level (1–5, like career skills, O-7), a cadence target (`targetSessionsPerWeek`, a count) and a
log of practice sessions (actual time, O-2). Longer plans and milestones ("play a concert by June") are a goal with
nodes that the hobby links to; planned weekly time is a capacity time plan on that goal (O-1); equipment, courses
and memberships are finance impacts or the baseline expense category `HOBBIES` (O-4). The module stores **no
money**.

Out of scope: recommendations, social features, practice reminders, any change to capacity or finance.

## 2. Tables (PLAN-DATABASE §6.3b)

All tables: `id uuid pk`, `owner_id uuid not null`, `created_at`, `updated_at`; versioned tables have
`version bigint not null default 0`. Indexes on `owner_id` and every FK.

**V80 `hobby`** — `name varchar(120) not null`, `priority smallint not null` (1–5), `status varchar(16) not null`
(`ACTIVE`, `PAUSED`, `STOPPED`), `desired_outcome varchar(500)`, `target_level smallint` (1–5, null = none),
`target_sessions_per_week smallint` (1–14, null = none), `time_windows varchar(500)` (free text: "weekday evenings"),
`goal_id uuid`, `node_id uuid`, `notes varchar(4000)`, `version`.
Constraints: `ck_hobby_priority`, `ck_hobby_status`, `ck_hobby_target_level`, `ck_hobby_target_sessions`,
`ck_hobby_node_needs_goal` (`node_id is null or goal_id is not null`), `ck_hobby_name_not_blank`,
`ux_hobby_owner_name` (unique `owner_id, lower(name)`), `uq_hobby_owner_id_id` (`owner_id, id`; FK target only →
`@NotViolable`).

**V81 `hobby_level_assessment`** — `hobby_id uuid not null`, `assessed_on date not null`, `level smallint not null`
(1–5), `note varchar(1000)`; no version (create/delete only). FK `fk_hobby_level_assessment_hobby`
(`owner_id, hobby_id`) → `hobby (owner_id, id)` `on delete cascade`; `ck_hobby_level_assessment_level`.
Max 200 assessments per hobby (`422`).

**V82 `hobby_practice_session`** — `hobby_id uuid not null`, `occurred_on date not null`,
`duration_minutes integer not null` (1–1440), `note varchar(1000)`, `version`.
FK `fk_hobby_practice_session_hobby` (`owner_id, hobby_id`) → `hobby` `on delete cascade`;
`ck_hobby_practice_session_duration`; index (`hobby_id, occurred_on desc`).

## 3. API (API-CONTRACT §9.11)

| Method and path | Notes |
|---|---|
| `GET /hobbies` | Paged, sort `priority asc, name asc`; filters `status`, `goalId` |
| `POST /hobbies` | `201`, `Location`, `ETag` |
| `GET`/`PUT`/`DELETE /hobbies/{hobbyId}` | `PUT`/`DELETE` need `If-Match`; delete cascades assessments and sessions |
| `POST /hobbies/{hobbyId}/assessments` | `200` with the hobby, its new current level and new `ETag` (like career) |
| `DELETE /hobbies/{hobbyId}/assessments/{hobbyAssessmentId}` | `204`; `If-Match` = the hobby's version (like career) |
| `GET /hobbies/{hobbyId}/sessions` | Paged, sort `occurredOn desc`; filters `from`, `to` |
| `POST /hobbies/{hobbyId}/sessions` | `201` |
| `PUT`/`DELETE /hobbies/{hobbyId}/sessions/{practiceSessionId}` | `If-Match` = session version |
| `GET /hobbies/week?weekOf=YYYY-MM-DD` | Read model, see below |

Derived fields on `Hobby` (computed, never stored): `currentLevel` (latest assessment by `assessedOn`, then
`createdAt`), `lastAssessedOn`, `levelGap` (`targetLevel - currentLevel`, null if either is missing),
`assessments` (newest first, embedded).

`GET /hobbies/week` (`HobbyWeek`): for the ISO week (Monday–Sunday) containing `weekOf` (default today via
`Clock`), one row per `ACTIVE` hobby: `hobbyId`, `name`, `targetSessionsPerWeek`, `sessionsThisWeek`,
`minutesThisWeek`, `plannedMinutes` (sum of the capacity plans of this week whose goal = the hobby's `goalId`,
from `CapacityQueries.weekSummary(owner, monday)`; `null` when the hobby has no goal). The response also carries
`capacityConflicts` (the week's capacity conflict types, which are week-level, not per goal). Nothing is written.

Schema names: `Hobby`, `HobbyRequest`, `HobbyLevelAssessment`, `HobbyLevelAssessmentRequest`,
`HobbyPracticeSession`, `HobbyPracticeSessionRequest`, `HobbyWeek`, `HobbyWeekEntry`, `HobbyStatus`.

Path variables: `{hobbyId}`, `{hobbyAssessmentId}`, `{practiceSessionId}`.

## 4. Rules

- Name unique per owner, case-insensitive: like career skills, a duplicate name is `422 BUSINESS_RULE_VIOLATED`
  (checked before the write; the unique index is the backstop).
- `assessedOn` and `occurredOn` must not be in the future (`400`).
- Status `STOPPED` keeps the history; sessions can still be logged only for `ACTIVE`/`PAUSED` hobbies (`422`).
- Goal link rules as README §2.3; `GoalDeleted`/`GoalNodesDeleted` clear `goal_id`/`node_id` on hobbies.

## 4a. Decisions taken during implementation

- `priority` is required; `status` defaults to `ACTIVE`.
- `levelGap` is `targetLevel − currentLevel` and may be negative (career's `gap` is clamped at 0).
- "Not in the future" means after today in UTC+14 (the module cannot read the owner's timezone).
- A `STOPPED` hobby takes no new sessions, but existing sessions can be corrected or deleted.
- `GET /hobbies/{hobbyId}/sessions/{practiceSessionId}` exists so that the `Location` of a new session resolves.
- `plannedMinutes` sums goal- and node-level plans of the hobby's goal; `0` if that goal has no plan this week.

## 5. Items

| ID | Item |
|---|---|
| BE-8.10 | Plan (this file, README, shared-doc sections) — done |
| BE-8.11 | V80 `hobby`; CRUD `/hobbies`, filters, sort; goal links through `GoalQueries` (404/400/422) — done |
| BE-8.12 | V81 assessments; `POST`/`DELETE` assessments; derived `currentLevel`, `levelGap`; limit 200 — done |
| BE-8.13 | V82 practice sessions; CRUD; date and duration rules — done |
| BE-8.14 | `GoalCleanup` listeners (`GoalDeleted`, `GoalNodesDeleted`) — done |
| BE-8.15 | `GET /hobbies/week` read model with `CapacityQueries` — done |
| BE-8.19 | Exit: `HobbiesIT`, `HobbiesConstraintsIT`, `HobbiesSecurityIT`, snapshot, docs ("implemented") — done |

## 6. Gate 8.2

A hobby with a target level and cadence links to a goal whose plan and weekly time live in goals and capacity;
assessments give the current level and gap; practice sessions are logged; the week view compares sessions with
the target and shows the capacity plan for the goal without writing anything; deleting the goal or nodes keeps the
hobby and clears the links; no money is stored. Every new endpoint is in the snapshot with 401, owner isolation and
precondition tests; `ConstraintCoverageIT`, `ModularityTests` and `LayeringTests` are green.
