# Extension 6 — `relationship` (BE-8.50…BE-8.59)

- Status: **implemented 2026-12-23** (BE-8.50…BE-8.59) on branch `feat/phase-8-relationship`, Gate 8.6 met; waits
  for the property merge (Flyway order).
- Spec: `project-instruction.md` §6.4 (relationship and living arrangement: private and optional, no other person
  as a user, no intimate details; practical requirements; money as separate finance line items with assumptions and
  activation dates, not one opaque "savings" number), §12.2, §13. Shared rules: [README](README.md) §2–§4, especially O-6 (read first).
- Package `dev.myatlas.relationship`, table prefix `relationship_`, path prefix `/api/v1/relationship`, OpenAPI tag
  `Relationship`, Flyway **V100–V101**: planned as V60–V69, renumbered because property merged as V90–V92 first.
- Allowed dependencies: `shared`, `goals`, `finance` (`FinanceQueries.goalImpacts`, read only).

## 1. Bounded context

A living plan describes a change of living arrangement (current → target arrangement, target date, status) and the
requirements that must be true first ("flat with two rooms", "notice period agreed", "budget for deposit"), each
ticked off by the owner. The plan links to a goal whose nodes carry the steps; moving costs, deposit and the new
rent are finance impacts on that goal (O-6), which the plan lists read-only. No partner profiles, contacts or
personal data about other people — only the owner's own free text. Data is sensitive: never logged, exported or
shown on the dashboard (O-11).

## 2. Tables (PLAN-DATABASE §6.3f)

**V100 `relationship_living_plan`** — `title varchar(160) not null`, `current_arrangement varchar(16) not null`
and `target_arrangement varchar(16) not null` (`LIVING_ALONE`, `WITH_PARTNER`, `WITH_FAMILY`, `SHARED_FLAT`,
`OTHER`), `target_date date`, `target_date_precision varchar(8)` (`DAY`, `MONTH`, `QUARTER`, `YEAR`, as goals),
`status varchar(16) not null` (`EXPLORING`, `PLANNED`, `IN_PROGRESS`, `DONE`, `DROPPED`), `goal_id`, `node_id`,
`notes varchar(4000)`, `version`. Checks for the enums, date/precision both or neither, node needs goal;
`uq_relationship_living_plan_owner_id_id` (FK target → `@NotViolable`).

**V101 `relationship_plan_requirement`** — child of a plan (`owner_id, plan_id` FK, `on delete cascade`), embedded
in the plan's `PUT` (full replacement): `text varchar(300) not null`, `category varchar(16) not null` (`HOUSING`,
`FINANCIAL`, `PRACTICAL`, `AGREEMENT`, `OTHER`), `met boolean not null default false`, `position smallint`.
Max 50 per plan.

## 3. API (API-CONTRACT §9.15)

| Method and path | Notes |
|---|---|
| `GET`/`POST /relationship/living-plans` | Paged, sort `updatedAt desc`; filters `status`, `goalId` |
| `GET`/`PUT`/`DELETE /relationship/living-plans/{livingPlanId}` | Body includes `requirements[]` (full replacement) |
| `GET /relationship/living-plans/{livingPlanId}/impacts` | The finance impacts of the plan's goal from `FinanceQueries.goalImpacts` (all categories and states, as finance returns them); empty list without a goal |

Derived on `RelationshipLivingPlan`: `requirementsMet`, `requirementsTotal`.

Schema names: `RelationshipLivingPlan`, `RelationshipLivingPlanRequest`, `RelationshipArrangement`,
`RelationshipLivingPlanStatus`, `RelationshipRequirement`, `RelationshipPlanImpact`.

Path variables: `{livingPlanId}`.

## 4. Rules

- `currentArrangement` ≠ `targetArrangement` unless either is `OTHER` (`400`).
- Requirements validated with field paths; over 50 → `422`.
- The impacts endpoint is read-only; there is no write path into finance.
- Goal links as README §2.3; cleanup clears them.

## 5. Items

| ID | Item |
|---|---|
| BE-8.50 | Plan — done |
| BE-8.51 | V100/V101 living plans with embedded requirements; CRUD, filters; goal links — done |
| BE-8.52 | `GET …/impacts` with `FinanceQueries`; `GoalCleanup` listeners — done |
| BE-8.59 | Exit: `RelationshipIT`, `RelationshipConstraintsIT`, `RelationshipSecurityIT`, snapshot, docs — done |

Implementation notes (2026-12-23):

- Requirements are stored with primary key `(plan_id, position)`, positions `0…49`
  (`ck_relationship_plan_requirement_position`), and the composite FK `(owner_id, plan_id)`. The requirement
  category is published as its own enum schema `RelationshipRequirementCategory`; `met` is optional in requests
  (default `false`).
- `targetDate` accepts `DAY`, `MONTH`, `QUARTER` and `YEAR`; `APPROXIMATE` → `400` (`targetDate.precision`,
  `InvalidEnum`). Equal arrangements → `400` (`targetArrangement`, `Different`); also enforced by
  `ck_relationship_living_plan_arrangement_change`.
- The module's Spring beans are named `relationshipGoalLinks` and `relationshipGoalCleanup`, because the copied
  career classes have the same simple names and default bean names would clash. Extensions that copy
  `GoalLinks`/`GoalCleanup` need the same.
- `GET …/impacts` is an unpaged array of `RelationshipPlanImpact` in finance's order (effective date) and does not
  change the plan or its version.

## 6. Gate 8.6

A living-arrangement change is a goal with nodes; the plan links to it, tracks requirements and lists the goal's
finance impacts without copying them; no data about other people is modelled; nothing is logged or exported;
deleting the goal clears links. Every new endpoint is in the snapshot with 401, owner isolation and precondition
tests; constraint, modularity and layering tests are green.
