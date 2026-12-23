# Extension 4 — `freelance` (BE-8.30…BE-8.39)

- Status: **BE-8.30 plan done 2026-12-24; BE-8.31…BE-8.39 implemented** in worktree `feat/phase-8-freelance`
  (Gate 8.4 met).
- Spec: `project-instruction.md` §6.6 (freelance and side projects: current side income, desired income and target
  date, desired project count and types, pipeline and milestones, weekly capacity and actual hours, expected vs actual
  income; realised payments recorded once in finance and linked to a project), §12.2.
  Shared rules: [README](README.md) §2–§4, especially **O-5** (read first).
- Package `dev.myatlas.freelance`, table prefix `freelance_`, path prefix `/api/v1/freelance`, OpenAPI tag
  `Freelance`, Flyway **V40–V49** (uses V40–V43). Merges after fitness.
- Allowed dependencies: `shared`, `goals`, `finance` (`FinanceQueries.goalImpacts`, read only).

## 1. Bounded context

Freelance keeps the side-business pipeline: a profile with the target monthly income and the kind and number of
projects the owner wants, the projects themselves (lead → completed/lost, client label, information-only estimated
value) and the hours worked on them (O-2). **Money that counts stays in finance (O-5):** current side income is the
finance baseline income source with `kind = FREELANCE`; expected income of a project is a finance `INCOME` impact
on the project's goal; actual income is that impact after `/realize`. The summary reads those impacts and shows
them next to the pipeline — it never stores, sums into or writes finance.

Out of scope: invoicing, tax, client CRM data (only a free-text label), time tracking timers, rates maths.

## 2. Tables (PLAN-DATABASE §6.3d)

**V40 `freelance_profile`** — one per owner (`ux_freelance_profile_owner`), `target_monthly_income_amount
numeric(19,4)`, `target_monthly_income_currency varchar(3)` (both or neither, `>= 0`), `target_date date`,
`desired_project_count smallint` (1–100), `desired_project_types varchar(500)`, `goal_id`, `node_id`,
`notes varchar(4000)`, `version`. `ck_freelance_profile_target_income`, `…_project_count`, `…_node_needs_goal`.

**V41 `freelance_project`** — `name varchar(160) not null`, `client_label varchar(160)`, `kind varchar(120)`
(free text: "web app", "consulting"), `stage varchar(16) not null` (`LEAD`, `PROPOSED`, `ACTIVE`, `PAUSED`,
`COMPLETED`, `LOST`), `closed_on date` (required iff stage `COMPLETED`/`LOST`), `estimated_value_amount`,
`estimated_value_currency` (information only, both or neither), `expected_start date`, `expected_end date`
(≥ start), `goal_id`, `node_id`, `notes`, `version`. `ck_freelance_project_stage`, `…_closed_on`,
`…_estimated_value`, `…_dates`, `…_node_needs_goal`, `uq_freelance_project_owner_id_id` (FK target →
`@NotViolable`); index (`owner_id, stage`).

**V42 `freelance_time_entry`** — `project_id not null`, `occurred_on date not null`, `duration_minutes integer
not null` (1–1440), `note varchar(1000)`, `version`. FK (`owner_id, project_id`) → `freelance_project`
`on delete cascade`; `ck_freelance_time_entry_duration`; index (`project_id, occurred_on desc`).

**V43 `freelance_project_income`** — the spec's "payment recorded in finance once and linked to a project":
`project_id not null` (FK → `freelance_project` `on delete cascade`), `impact_id uuid not null` (a logical
reference to a finance goal impact, no FK across modules), primary key (`project_id, impact_id`),
`ux_freelance_project_income_impact` (`owner_id, impact_id`: one impact belongs to at most one project). Maintained
through the project's `PUT` (`incomeImpactIds[]`, full replacement, max 50).

## 3. API (API-CONTRACT §9.13)

| Method and path | Notes |
|---|---|
| `GET`/`PUT /freelance/profile` | Singleton, `"0"` before the first write |
| `GET`/`POST /freelance/projects` | Paged, sort `stage` (pipeline order), then `name`; filters `stage`, `goalId` |
| `GET`/`PUT`/`DELETE /freelance/projects/{freelanceProjectId}` | Delete cascades time entries |
| `GET`/`POST /freelance/projects/{freelanceProjectId}/time-entries` | Paged, sort `occurredOn desc`; filters `from`, `to` |
| `GET`/`PUT`/`DELETE /freelance/projects/{freelanceProjectId}/time-entries/{timeEntryId}` | `GET` added so the `201` `Location` resolves |
| `GET /freelance/summary?from=&to=` | Read model, below (default: current calendar month via `Clock`) |

Derived on `FreelanceProject`: `minutesLogged` (all time), `lastWorkedOn`, `incomeImpactIds` (stored links whose
impact still exists).

Income links: every id in `incomeImpactIds` must be one of the owner's finance impacts
(`FinanceQueries.goalImpacts`) — unknown → `404`; category not `INCOME` → `422`; already linked to another project
→ `422`. Finance publishes no deletion event, so a link whose impact was deleted is ignored on read and dropped on
the project's next write.

`GET /freelance/summary` (`FreelanceSummary`): `target` (profile target income and date, as entered);
`projectsByStage` (counts); `activeProjectCount` vs `desiredProjectCount`; `minutesInPeriod` per project; and
`income` per project: the linked `INCOME` impacts as finance returns them (`impactId`, `title`, `state`,
`money`, `frequency`, `effectiveFrom`, `effectiveTo`), grouped as `expected` (`PLANNED`, `SCENARIO`, `COMMITTED`)
and `realised` (`REALIZED`); plus `unassignedIncome`: `INCOME` impacts of the profile's goal that no project links.
Each impact appears once. Amounts are
**listed, not summed** across currencies; per currency, `expectedMonthly`/`realisedMonthly` totals of monthly
impacts may be given if the calculation is plain (one-time impacts are listed only). The baseline `FREELANCE` income
is not read (the finance screens show it). Logic in a pure `FreelanceSummaryCalculator` + unit test.

Schema names: `FreelanceProfile`, `FreelanceProfileRequest`, `FreelanceProject`, `FreelanceProjectRequest`,
`FreelanceProjectStage`, `FreelanceTimeEntry`, `FreelanceTimeEntryRequest`, `FreelanceSummary`,
`FreelanceSummaryProject`, `FreelanceSummaryIncome`.

Path variables: `{freelanceProjectId}`, `{timeEntryId}`.

## 4. Rules

- `closedOn` required for `COMPLETED`/`LOST`, forbidden otherwise (`400`); not in the future.
- Time entries only for projects not `LOST` (`422`); `occurredOn` not in the future.
- `estimatedValue` is information only (O-4): never summed into the income totals and never sent to finance.
- Goal links as README §2.3; cleanup clears them.

## 5. Items

| ID | Item |
|---|---|
| BE-8.30 | Plan — done |
| BE-8.31 | V40 profile; `GET`/`PUT /freelance/profile` — done |
| BE-8.32 | V41 projects; CRUD, stages, filters; goal links — done |
| BE-8.33 | V42 time entries; CRUD — done |
| BE-8.34 | V43 project ↔ finance income links (`incomeImpactIds`), validated through `FinanceQueries` — done |
| BE-8.35 | `GoalCleanup` listeners — done |
| BE-8.36 | `GET /freelance/summary` (expected vs realised per project, unassigned income; no double counting) — done |
| BE-8.39 | Exit: `FreelanceIT`, `FreelanceConstraintsIT`, `FreelanceSecurityIT`, calculator test, snapshot, docs — done |

## 6. Gate 8.4

A side-business goal links the profile and projects; expected and realised income come only from finance impacts
of the linked goals and appear side by side in the summary without being stored or counted twice; time on projects
is logged; deleting the goal clears links. Every new endpoint is in the snapshot with 401, owner isolation and
precondition tests; constraint, modularity and layering tests are green.
