# Phase 8 — parallel domain extensions (BE-8.10…BE-8.69)

- Status: **planned 2026-12-23** (BE-8.10, 8.20, 8.30, 8.40, 8.50 and 8.60 are this plan); **all six extensions
  merged 2026-12-23** (fitness #36, freelance #37, hobbies #38, property #39, relationship #40, trading learning
  #41), Gates 8.2…8.7 met for the backend. Extension 1, `career` (BE-8.00…BE-8.09), is merged (PR #34) and is the
  reference implementation.
- Purpose: build extensions 2–7 at the same time, each in its own git worktree, branch and Copilot session,
  without merge conflicts and without the extensions overlapping each other or the core modules.
- Source: `project-instruction.md` §2.2, §6.3–§6.8, §12.2, §13 and §18 Phase 8; [roadmap](../roadmap.md) §1 and
  Phase 8; [DOMAIN-MODULES](../../architecture/DOMAIN-MODULES.md); [API-CONTRACT](../../architecture/API-CONTRACT.md)
  §9.11–§9.16; [PLAN-DATABASE](../../plan/PLAN-DATABASE.md) §6.3b–§6.3g.

## 1. The six extensions

| # | Module (package) | Plan | IDs | Flyway range | Branch / worktree | Gate |
|---|---|---|---|---|---|---|
| 2 | `hobbies` (`dev.myatlas.hobbies`) | [hobbies.md](hobbies.md) | BE-8.10…8.19 | V80–V82 (renumbered from V23–V29, merged after fitness and freelance) | `feat/phase-8-hobbies` | 8.2 |
| 3 | `fitness` (`dev.myatlas.fitness`) | [fitness.md](fitness.md) | BE-8.20…8.29 | V30–V39 | `feat/phase-8-fitness` | 8.3 |
| 4 | `freelance` (`dev.myatlas.freelance`) | [freelance.md](freelance.md) | BE-8.30…8.39 | V40–V49 | `feat/phase-8-freelance` | 8.4 |
| 5 | `property` (`dev.myatlas.property`) | [property.md](property.md) | BE-8.40…8.49 | V90–V92 (renumbered from V50–V59, merged after hobbies took V80–V82) | `feat/phase-8-property` | 8.5 |
| 6 | `relationship` (`dev.myatlas.relationship`) | [relationship.md](relationship.md) | BE-8.50…8.59 | V100–V101 (renumbered from V60–V69, merged after property took V90–V92) | `feat/phase-8-relationship` | 8.6 |
| 7 | `tradinglearning` (`dev.myatlas.tradinglearning`) | [trading-learning.md](trading-learning.md) | BE-8.60…8.69 | V110–V113 (renumbered from V70–V79, merged after relationship took V100–V101) | `feat/phase-8-trading-learning` | 8.7 |

Worktrees live next to the main checkout in `../atlas-microservices-worktrees/<module>` (one per branch). Each
extension is **one PR with one commit per backlog item**, like `career` and Phase 6. `x0` is the plan (this
document and the module file), `x1…x8` are the items, `x9` is the exit item.

## 2. Rules for every extension session

1. **Scope.** Implement only your module file. Do not change another extension, and do not change `shared`,
   `profile`, `ikigai`, `goals`, `finance`, `capacity`, `dashboard`, `export` or `onboarding` code. You may *call*
   the published read APIs listed in your plan (`GoalQueries.goal`/`hasNode`, `FinanceQueries.goalImpacts`,
   `CapacityQueries.weekSummary`) and listen to `GoalDeleted`/`GoalNodesDeleted`. If you find you need a change in
   one of those modules (a new published query, a new `ErrorCode`, a new shared type), stop and ask the owner: it
   becomes a separate small PR to `main` that every extension then rebases onto.
2. **Not a second goal system.** Plans, milestones and deadlines are goals and nodes; time is a `capacity` time
   plan; money that should count is a `finance` goal impact or baseline item. Extension records only *link* to a
   goal/node (`goalId`, `nodeId`), exactly like `career` (copy its `GoalLinks`/`GoalCleanup` pattern into your own
   module; extensions never depend on each other, so the small duplication is intended).
3. **Goal references** behave like career (API-CONTRACT §9.10): unknown or another owner's goal/node → `404`;
   `nodeId` without `goalId` → `400`; a *new* link to an archived goal → `422`; `GoalDeleted` clears `goalId` and
   `nodeId`, `GoalNodesDeleted` clears `nodeId`, in the deleting transaction; the record stays and its version
   increases.
4. **Flyway.** Use only your range, starting at its first number (gaps between ranges are fine). File names
   `V<n>__<module>_<description>.sql`; tables and constraints carry your prefix (`hobby_`, `fitness_`,
   `freelance_`, `property_`, `relationship_`, `trading_`). No migration touches another module's tables.
5. **API.** Paths only under your prefix (`/api/v1/hobbies`, `/api/v1/fitness/`, `/api/v1/freelance/`,
   `/api/v1/property/`, `/api/v1/relationship/`, `/api/v1/trading/`), one OpenAPI tag per module. Use exactly the
   path-variable names in your plan. They are unique across the code base; never use `{goalId}`, `{nodeId}`,
   `{skillId}`, `{itemId}`, `{assessmentId}`, `{impactId}` or any other existing name, because `SecurityIT`
   selects its goal matrix by `{goalId}`. Goal references are query or body parameters.
6. **OpenAPI schema names** start with the module word (`Hobby…`, `Fitness…`, `Freelance…`, `Property…`,
   `Relationship…`, `Trading…`), set with `@Schema(name = …)` on every request and response record, so two
   modules can never publish the same schema name. Use the names in your plan.
7. **Conventions** as in career: versioned resources with `ETag`/`If-Match` on `PUT`/`DELETE`
   (`"0"` before the first write of a singleton), full replacement with `PUT` (no `PATCH`), creates need
   neither `If-Match` nor `Idempotency-Key`, lists are paged (`PageResponse`) with the documented default sort,
   `@RetryOnConcurrentWrite` on writes, the `Clock` bean for "today", `400 VALIDATION_FAILED` with field paths,
   `422 BUSINESS_RULE_VIOLATED` for limits. Money is `{ "amount": "…", "currency": "…" }`, measured values
   `{ "value": "…", "unit": "…" }`, planned dates `{ "date": "…", "precision": "…" }` (API-CONTRACT §5); other
   decimals (rates, prices, quantities) are JSON strings too. Nothing is looked up, fetched, generated or
   recommended: links, levels, prices and targets are what the owner entered.
8. **Tests** (all in your module's test package, none in shared test classes):
   - `<Module>IT` for the API behaviour and the goal-link clean-up;
   - `<Module>ConstraintsIT extends AbstractConstraintsIT` with a negative test for every named constraint and
     `@NotViolable` on the class for unique keys that only exist as FK targets (see `CareerConstraintsIT`);
   - `<Module>SecurityIT extends AbstractOwnerIsolationIT` for the cross-owner `404` matrix, references to
     another owner's resources and owner-only collections (see `CareerSecurityIT`);
   - unit tests for every calculation (`…CalculatorTest`, `…EvaluatorTest`).
   **Do not edit** `SecurityIT` (its `401` matrix picks up your operations from the snapshot automatically),
   `ConstraintCoverageIT`, `MigrationIT`, `ModularityTests` or `LayeringTests`.
9. **Docs you own:** your module file in this folder, your section of API-CONTRACT (§9.11–§9.16), your section
   of PLAN-DATABASE (§6.3b–§6.3g) and your heading in `src/main/resources/db/migration/README.md`. Replace
   "planned" with "implemented" there in your exit item. The rows for your module in the shared tables of
   DOMAIN-MODULES, PLAN-DATABASE §5 and API-CONTRACT §11.1 are already written; edit them only if the design
   changes. **Do not edit `docs/implementation/roadmap.md`**: the integration session (the main checkout)
   updates its status after each merge; report your item status in the PR description.
10. **Verify** with JDK 25 and Docker: `./mvnw -B verify` green (Testcontainers ITs must run). Regenerate the
    snapshot with `./mvnw -B verify -Dopenapi.update=true` and review the diff (additive only).

## 3. Merging and rebasing

- **Merge order** follows the Flyway ranges: hobbies → fitness → freelance → property → relationship → trading
  learning. The test stage runs Flyway on start-up with `outOfOrder` off, so a lower version merged after a higher
  one fails validation there. A PR that is ready early waits, or — if the owner wants it merged first — renumbers
  its migrations into the next free range above the highest version on `main` (V80+, then V90+) before merging,
  and updates its plan, PLAN-DATABASE section and migration README heading.
- Before merging, rebase on `main`:
  1. `git fetch origin && git rebase origin/main`
  2. `docs/api/openapi.json` conflicts are **never merged by hand**: take `main`'s file
     (`git checkout origin/main -- docs/api/openapi.json`), continue the rebase, then regenerate with
     `./mvnw -B verify -Dopenapi.update=true` and commit the result as "regenerate OpenAPI snapshot".
  3. Shared docs: keep both sides; each module edits only its own section, so conflicts there are rare and
     mechanical.
  4. Run the full `./mvnw -B verify` again after the rebase.
- After each merge, the integration session updates the roadmap (status of the items and gate) in a small
  `docs(roadmap)` PR or together with the next extension's merge.

## 4. Cross-module overlaps (decided 2026-12-23)

Planning the six together showed where they would otherwise duplicate each other or the core modules. These
decisions bind every extension.

| ID | Overlap | Decision |
|---|---|---|
| O-1 | **Planned time** (hobby practice, training, freelance capacity, study hours) | Always a `capacity` time plan on the linked goal/node. No extension stores planned minutes per week. A cadence target (`targetSessionsPerWeek` in hobbies and fitness) is a count, not time, and is not fed into capacity. |
| O-2 | **Actual time** (practice sessions, training sessions, freelance hours, study minutes) | Each module keeps its own log with domain fields; `capacity` stays plan-only and no extension writes to it. Common field names: `occurredOn` (date) and `durationMinutes` (1–1440). There is no shared time-log table. |
| O-3 | **One activity, one module** (e.g. swimming: hobby skill or training?) | The owner decides where an activity lives. A session is logged in exactly one module; extensions never reference each other's records. A hobby practises a skill (level, outcome); fitness tracks the body and training (metrics, effort). |
| O-4 | **Money in extensions** (equipment, courses, supplements, deal values, property figures, paper-trade results) | Anything that should count in projections or the dashboard is a finance goal impact (or baseline item) on the linked goal, entered through the finance API. Extension money fields are **information only** (`cost`, `estimatedValue`, property assumptions, trade results) and never enter finance, projections or the dashboard. Hobbies stores no money at all (equipment and courses → finance impacts on the hobby's goal, recurring costs → baseline expense category `HOBBIES`); a gym membership is a baseline expense `GYM`. |
| O-5 | **Freelance income vs finance** | Current side income is the finance baseline income source with `kind = FREELANCE` (not copied); expected income is finance `INCOME` impacts (`PLANNED`/`SCENARIO`/`COMMITTED`) on the project's goal; actual income is the same impact after `/realize` (`REALIZED`). A project stores only links to its impact ids (one project per impact) and reads them through `FinanceQueries.goalImpacts` to show expected and actual side by side; it stores no payment amounts, so nothing is counted twice (§6.6). |
| O-6 | **Moving and housing money** (property and relationship both mention rent, deposits, rental income) | Each amount is one finance impact on exactly one goal (the property goal or the living-arrangement goal). Property evaluations never create impacts; relationship only lists the impacts of its goal. |
| O-7 | **Self-assessed levels** (career skills, hobbies, trading topics) | Hobbies copies the career shape (dated assessments, level 1–5, latest = current, `gap`). Trading topics keep only one current `selfAssessedLevel` (no history). No shared code; extensions do not depend on `career`. |
| O-8 | **Body data** (profile personal context vs fitness) | The profile keeps the onboarding height/weight; fitness keeps its own dated metric history. Neither reads nor syncs the other. Fitness derives no health values (no BMI, no recommendations, §6.5). |
| O-9 | **Learning resources** (trading education, hobby courses) | Books, courses and videos can be career learning items linked to the same goal; trading topics and hobbies do not get their own resource tables. |
| O-10 | **Life Dimensions** | Through the linked goal only (its primary and secondary areas). Extension records carry no area keys. |
| O-11 | **Read models and exports** | No extension changes `dashboard`, Connections or `export` in Phase 8; extension data is shown only through its own endpoints. Fitness and relationship data are sensitive (§1.1, §13) and are never logged. |

## 5. Shared code the extensions rely on (prepared on `main` before the worktrees)

- `AbstractOwnerIsolationIT` (test): the cross-owner `404` matrix for one module's path prefix; `CareerSecurityIT`
  is the template.
- `@NotViolable` (test): declares a module's not-violable constraints on its own `*ConstraintsIT`;
  `ConstraintCoverageIT` reads it.
- Pre-written rows for all six extensions in DOMAIN-MODULES §1/§3/§4, PLAN-DATABASE §5 and API-CONTRACT §11.1, and
  one section per extension in API-CONTRACT, PLAN-DATABASE and the migration README.
