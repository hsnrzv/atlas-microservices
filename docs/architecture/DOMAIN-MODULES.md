# Domain modules and allowed dependencies (atlas-backend)

- Status: **Proposed** module map (Phase 0). Implemented modules: **none yet**. Phase 1 contains only
  `dev.myatlas.AtlasApplication`; `ModularityTests` verifies the (empty) module model on every build.
- Decisions: [ADR-0002](../adr/0002-modular-monolith-with-spring-modulith.md) (modular monolith),
  [ADR-0004](../adr/0004-database-schema-strategy.md) (table ownership).
- Source: `project-instruction.md` §5–§8, §11.1–§11.4, §12.2–§12.3.

## 1. Module map

Each module is a direct sub-package of `dev.myatlas` and is created with its first feature (no empty
packages). Phase numbers refer to `project-instruction.md` §18.

| Module | Package | Owns | Main public operations | Table prefix | Phase |
|---|---|---|---|---|---|
| `shared` (open) | `dev.myatlas.shared` | Cross-cutting **value types and SPIs only**: `OwnerId`, `CurrentOwner`, `Money`/`CurrencyCode`, `Frequency`, `DatePrecision`/`PlannedDate`, `Clock` access, paging types, base error types, `OwnerDataEraser`/`OwnerDataExporter` SPIs | none (library) | none | 3 |
| `profile` | `dev.myatlas.profile` | Internal user (`owner_id`) and IdP subject mapping, profile, preferences (locale, timezone, currency, units, week start, theme), optional personal context, baseline snapshots, account export/deletion orchestration | Read/update profile and preferences; resolve current owner; `GET /api/v1/me` (the signed-in user's display name; Phase 9) | `profile_` | 3 |
| `onboarding` | `dev.myatlas.onboarding` | Wizard step state, completion/reopen, baseline-capture workflow (delegates data to owning modules) | Read/save step, complete, reopen | `onboarding_` | 3 |
| `ikigai` | `dev.myatlas.ikigai` | Per-owner Life Dimension (Ikigai area) settings: label, colour token, order, hidden and focus flags for the 7 canonical keys | List/update areas; set focus areas; validate area keys | `ikigai_` | 3 |
| `goals` | `dev.myatlas.goals` | Goals, goal-node tree (MILESTONE/TASK/CHECKPOINT), statuses, progress policy and roll-up, node dependencies + unlock state + overrides, notes, rewards, goal links, goal-area assignment, change log | CRUD goals/nodes, complete/reopen, dependencies, focus tree, progress explanation, timeline read model | `goal_` | 3 |
| `finance` | `dev.myatlas.finance` | Financial baseline (income, expenses, saving positions), goal financial impacts (planned/scenario/committed/realized), scenarios, monthly projection | CRUD baseline, define impact, realize impact, calculate projection | `finance_` | 6 (API draft in 3) |
| `capacity` | `dev.myatlas.capacity` | Weekly availability, time commitments, effort estimates per goal/node, over-capacity detection | Read/update capacity, capacity summary with conflicts | `capacity_` | 6 |
| `dashboard` | `dev.myatlas.dashboard` | **No own business data.** Read-only aggregation of published module read models | Get dashboard view model; Connections read model (goal ↔ Life Dimension associations, Phase 5; possible finance impacts, Phase 6) | none (or `dashboard_` for a persisted read model, only if needed) | 3 (step 7), 5 |
| `export` | `dev.myatlas.export` | **No own business data.** Read-only, filtered export data for the client-side renderers (§14): roadmap and calendar | Get roadmap export, get calendar export | none | 7 |
| `career` | `dev.myatlas.career` | Professional development (Phase 8, first extension): current/target role, skills with dated self-assessments (current level and gap derived), learning items (books, courses, certifications, practice projects) with user-supplied links and cost estimates. Links to goals/nodes; no own goal system | Profile get/replace, skill CRUD + assessments, learning-item CRUD with filters | `career_` | 8 |
| `hobbies` | `dev.myatlas.hobbies` | Extension 2 (implemented, [plan](../implementation/phase-8/hobbies.md)): hobbies with priority, status, desired outcome, target level and session cadence; dated level self-assessments; practice-session log; week view against capacity plans. No money | Hobby CRUD + assessments, practice sessions, week view | `hobby_` | 8 |
| `fitness` | `dev.myatlas.fitness` | Extension 3 (implemented, [plan](../implementation/phase-8/fitness.md)): fitness profile (baseline and target cadence, rest days), user-defined metrics with targets and dated entries, training-session log, product notes (information-only cost). No health inference; sensitive | Profile get/replace, metric CRUD + entries, sessions, product notes, week view | `fitness_` | 8 |
| `freelance` | `dev.myatlas.freelance` | Extension 4 (implemented, [plan](../implementation/phase-8/freelance.md)): side-business profile (target income, desired projects), project pipeline, time entries, links from projects to finance `INCOME` impacts; expected vs realised summary read from finance | Profile get/replace, project CRUD, time entries, summary | `freelance_` | 8 |
| `property` | `dev.myatlas.property` | Extension 5 (implemented BE-8.41…BE-8.49, [plan](../implementation/phase-8/property.md)): property candidates with cost items and financing options; deterministic, documented evaluation (no advice, no tax) | Candidate CRUD, evaluation | `property_` | 8 |
| `relationship` | `dev.myatlas.relationship` | Extension 6 (implemented, [plan](../implementation/phase-8/relationship.md)): living-arrangement plans with requirements; lists the finance impacts of the plan's goal. No data about other people; sensitive | Living-plan CRUD, impacts view | `relationship_` | 8 |
| `tradinglearning` | `dev.myatlas.tradinglearning` | Extension 7 (implemented, [plan](../implementation/phase-8/trading-learning.md)): study topics, journal, paper/real trade log with deterministic results, risk reviews. No signals, market data or advice | Topic, journal, trade and risk-review CRUD, trade summary | `trading_` | 8 |
| Domain extensions | `career`, `hobbies`, `fitness`, `freelance`, `property`, `relationship`, `tradinglearning` | Typed details attached to goals/nodes and domain tracking records. **Never a second goal system** | Domain use cases and read models | `career_`, `hobby_`, `fitness_`, `freelance_`, `property_`, `relationship_`, `trading_` | 8 |
| `ai` | `dev.myatlas.ai` | `AiPlanningPort`, provider adapters, versioned suggestion schemas, data-scope selection, suggestion audit and approval | Generate suggestion (dry-run), review, apply via normal use cases | `ai_` | 11 |

UI vocabulary differs from these domain names (Destination = `Goal`, Waypoint/Step = `GoalNode`,
My Atlas = dashboard, ...). See the mapping in [API-CONTRACT §2](API-CONTRACT.md#2-ui-vocabulary-mapping).

### Proposed refinement: goal-to-area assignment is owned by `goals`

§11.3 lists "goal-area assignments" under `ikigai`. This plan proposes that **`goals` owns the
assignment** (`goal_ikigai_area`, part of the Goal aggregate) and references areas by their **stable
canonical key** (`CAREER`, `FINANCE`, `HEALTH`, `LOVE`, `PASSION`, `FRIENDSHIP`, `FAMILY`):

- Goal creation with a primary area and secondary areas (§3.5) stays one atomic use case.
- `ikigai` does not need to know about goals, and `goals` depends only on ikigai's small key-validation
  API, so there is no dependency cycle.
- Area customisation (labels, colours, hidden flags) stays in `ikigai`.

The alternative (ikigai owns assignments) would make ikigai depend on goals' events and split goal
creation into two calls. This is open decision **B-3** in [PLAN-BACKEND](../plan/PLAN-BACKEND.md).

## 2. Internal structure of a module

```text
dev/myatlas/goals/
  package-info.java        # @ApplicationModule(allowedDependencies = {"shared", "ikigai"})
  GoalQueries.java         # published Java API (interface) for other modules (read side)
  GoalSummary.java         # published read DTO (record)
  GoalArchived.java ...    # published domain events (records)
  api/                     # internal: REST controllers, request/response records, API error mapping
  application/             # internal: use cases, transactions, authorization (owner) checks
  domain/                  # internal: entities, value objects, rules (progress, dependency graph)
  infrastructure/          # internal: Spring Data repositories, JPA mappings, adapters
```

Rules (from `project-instruction.md` §11.3–§11.4, enforced where possible):

1. **Published API = module base package** (plus packages explicitly marked `@NamedInterface`). The
   sub-packages `api`, `application`, `domain` and `infrastructure` are internal. Spring Modulith's
   `verify()` fails the build if another module references them.
2. `api` holds REST controllers, request/response DTOs and API error mapping. It calls `application`
   only. **JPA entities are never returned** from controllers.
3. `application` holds use cases. It owns **transaction boundaries** (`@Transactional`) and
   **authorization**: every query/mutation is scoped by the `owner_id` from `CurrentOwner`, never by a
   client-supplied owner.
4. `domain` holds business entities, value objects and rules. Avoid Spring MVC and persistence
   annotations where practical. Domain logic is unit-testable without Spring. Whether JPA annotations sit
   on domain entities or on separate persistence models is a per-module choice; see open decision B-4 in
   PLAN-BACKEND.
5. `infrastructure` holds repositories, JPA mappings and external adapters. **Repositories are never
   used by another module.**
6. A module reads and writes **only its own tables** (ADR-0004). Cross-module data comes through
   published APIs or events.
7. `dashboard` may call published module APIs or read published read models. It must not access other
   modules' repositories.
8. Domain extension modules attach typed details to goals/nodes through goals' published API. They do
   not replace the shared hierarchy (§5.1).
9. `shared` contains no business rules and no persistence. It may not depend on any business module.
10. No dependency cycles between modules (checked by `ApplicationModules.verify()`).

## 3. Allowed dependencies

"Depends on" means it may call the target's published API and listen to its events. Each module declares
its list in `package-info.java` (`@ApplicationModule(allowedDependencies = ...)`), so an undeclared
dependency fails `ModularityTests`.

| Module | May depend on | Must not depend on | Reason |
|---|---|---|---|
| `shared` | (none) | any business module | Foundation types only |
| `profile` | `shared` | everything else | Root of ownership; account deletion/export uses the `shared` SPIs, which every module implements (dependency inversion) |
| `ikigai` | `shared` | `goals` and others | Area settings are independent; defaults are created lazily per owner |
| `goals` | `shared`, `ikigai`, `profile` | `finance`, `capacity`, `dashboard` | Validates area keys; publishes events for others. `profile` was added in Phase 4 only to listen to `OwnerRegistered` for the demo goal (B-11); no cycle, because `profile` depends only on `shared` |
| `finance` | `shared`, `goals` | `capacity`, `dashboard` | Validates goal references; reacts to `GoalDeleted`/`GoalNodesDeleted`. Publishes `FinanceQueries` (dashboard money tile, possible impacts) and `FinanceOnboarding` (onboarding step) |
| `capacity` | `shared`, `goals` | `finance`, `dashboard` | Estimates per goal/node; reacts to `GoalDeleted`/`GoalNodesDeleted`. Publishes `CapacityQueries` (weekly summary) |
| `onboarding` | `shared`, `profile`, `ikigai`, `finance` | `goals`, `dashboard` | Orchestrates baseline capture (§6.1: focus areas, preferences, personal context, financial baseline) by calling the owning modules' use cases. `ikigai` was added in the Phase 2 review for the `areas` step (FQ-17); it creates no cycle because `ikigai` depends only on `shared` |
| `dashboard` | `shared`, `profile`, `ikigai`, `goals`, `finance`, `capacity` | (nothing depends on `dashboard`) | Read-only aggregation |
| `export` | `shared`, `goals`, `ikigai`, `profile`, `finance` | (nothing depends on `export`) | Read-only; reads goals, notes and impacts only through `GoalQueries` and `FinanceQueries`, and private data only when asked for |
| `career` (Phase 8) | `shared`, `goals` | other extensions, `finance`, `capacity`, `dashboard` | First extension: profile, skills, learning items. Validates goal/node references through `GoalQueries`; reacts to `GoalDeleted`/`GoalNodesDeleted`. Study time and money are planned in `capacity` and `finance` for the same goal, so `career` needs neither |
| `hobbies` (Phase 8) | `shared`, `goals`, `capacity` | other extensions, `finance`, `dashboard` | Goal links through `GoalQueries`; week view reads `CapacityQueries`; clears references on `GoalDeleted`/`GoalNodesDeleted` |
| `fitness` (Phase 8) | `shared`, `goals`, `capacity` | other extensions, `profile`, `finance`, `dashboard` | As `hobbies`; does not read the profile's height/weight |
| `freelance` (Phase 8) | `shared`, `goals`, `finance` | other extensions, `capacity`, `dashboard` | Reads `FinanceQueries.goalImpacts` for income links and the summary; never writes finance |
| `property` (Phase 8) | `shared`, `goals` | other extensions, `finance`, `capacity`, `dashboard` | Evaluation is local and creates no finance data |
| `relationship` (Phase 8) | `shared`, `goals`, `finance` | other extensions, `capacity`, `dashboard` | Reads `FinanceQueries.goalImpacts` for the plan's goal |
| `tradinglearning` (Phase 8) | `shared`, `goals` | other extensions, `finance`, `capacity`, `dashboard` | Trade results are information only |
| extensions | `shared`, `goals`, `finance`, `capacity` | each other, `dashboard`, `ai` | Attach to core concepts only |
| `ai` (later) | `shared` + published APIs of the modules it reads/applies | anything internal | Applies approved suggestions only through normal use cases (§8.1) |

```mermaid
flowchart TD
    subgraph core["Core modules (Phase 3 / 6)"]
        profile["profile"]
        ikigai["ikigai"]
        goals["goals"]
        finance["finance"]
        capacity["capacity"]
        onboarding["onboarding"]
        dashboard["dashboard<br/>(read-only)"]
        export["export<br/>(read-only)"]
    end
    subgraph later["Later phases"]
        ext["domain extensions<br/>(career, hobbies, fitness, freelance,<br/>property, relationship, tradinglearning)"]
        ai["ai<br/>(Phase 11)"]
    end
    shared[["shared (open)<br/>value types + SPIs"]]

    goals --> ikigai
    goals -.->|OwnerRegistered, demo data| profile
    finance --> goals
    capacity --> goals
    onboarding --> profile
    onboarding --> ikigai
    onboarding --> finance
    dashboard --> profile
    dashboard --> ikigai
    dashboard --> goals
    dashboard --> finance
    dashboard --> capacity
    export --> profile
    export --> ikigai
    export --> goals
    export --> finance
    ext --> goals
    ext --> finance
    ext --> capacity
    ai -.->|published APIs only| goals
    ai -.-> finance
    ai -.-> capacity
    ai -.-> ikigai

    profile --> shared
    ikigai --> shared
    goals --> shared
    finance --> shared
    capacity --> shared
    onboarding --> shared
    dashboard --> shared
    export --> shared
```

## 4. Events

In-process Spring application events (§8.3); no broker. Event types are immutable records in the
publishing module's base package and carry IDs plus `ownerId`, never sensitive values such as amounts or
note text.

| Module | Publishes | Consumed by (planned) |
|---|---|---|
| `profile` | `OwnerRegistered`, `PreferencesChanged` (currency, timezone, week start) | `goals` demo-data seeding (B-11, only with `atlas.demo-data.enabled`); `dashboard` cache invalidation (if any) |
| `onboarding` | `OnboardingCompleted`, `OnboardingReopened` | (frontend reads state; no backend consumer yet) |
| `ikigai` | `IkigaiAreasChanged` | `dashboard` (if cached) |
| `goals` | `GoalCreated`, `GoalUpdated`, `GoalArchived`, `GoalRestored`, `GoalDeleted`, `GoalNodesDeleted`, `GoalNodeCompleted`, `GoalNodeReopened`, `GoalDependencyChanged` | `finance`, `capacity`, `career` and the extensions `hobbies`, `fitness`, `freelance`, `property`, `relationship`, `tradinglearning` (reference clean-up on goal and node deletion), `dashboard`, later `ai` audit |
| `finance` | `FinancialBaselineChanged`, `GoalFinancialImpactChanged` | `dashboard` |
| `capacity` | `TimeCapacityChanged` | `dashboard` |

Phase 3 status: the `profile` and `goals` events are published (`GoalRestored` was added for the archive/restore
pair). `OnboardingCompleted`, `OnboardingReopened` and `IkigaiAreasChanged` are not published yet because nothing
consumes them; they are added together with their first consumer. The dashboard is computed per request and needs
no events. Phase 6: `goals` adds `GoalNodesDeleted` (the deleted subtree's node IDs); `finance` and `capacity`
listen synchronously to it and to `GoalDeleted`. Archiving keeps their data. `FinancialBaselineChanged`,
`GoalFinancialImpactChanged` and `TimeCapacityChanged` are not published, because the dashboard reads
`FinanceQueries` and `CapacityQueries` per request. Phase 8: `career` listens to `GoalDeleted` and
`GoalNodesDeleted` in the same way, but clears its references instead of deleting its records (a skill or a book
outlives the goal it served). It publishes no events yet. Extensions 2–7 (implemented, [phase-8](../implementation/phase-8/README.md)) follow
the `career` pattern: they clear `goalId`/`nodeId` on these two events in the deleting transaction and publish no
events.

Delivery rules:

- A listener that must stay consistent with the publisher's transaction (for example reference clean-up
  on `GoalDeleted`) runs **synchronously in the same transaction** (`@EventListener` or
  `@TransactionalEventListener(phase = BEFORE_COMMIT)`).
- Side-effect-only listeners (read-model refresh, later notifications) use Spring Modulith's
  `@ApplicationModuleListener` (after commit, in a new transaction). Before the first such listener with
  a durable effect is added, enable the Spring Modulith event publication registry
  (`spring-modulith-starter-jpa`, table set created by Flyway), so failed deliveries are retried and not
  lost. This is open decision B-5.
- Listeners are idempotent.
- Exception: the demo-data seeder (B-11) listens to `OwnerRegistered` after commit, **synchronously** in a new
  transaction, so the sample goal exists before the first response. It is best effort: a failure is logged and
  not retried, which is acceptable for demo data and needs no publication registry.
- No transactional outbox to external systems until there is an external consumer (§8.3).

## 5. Cross-cutting concerns

| Concern | Location | Notes |
|---|---|---|
| Current owner | `shared.security.CurrentOwner` (interface); implementation in `profile` | Maps OIDC `iss` + the configured subject claim (`atlas.security.subject-claim`, `oid` on Entra) to `owner_id`, the same for a bearer token and a web session (ADR-0005 and its 2026-12-28 amendment) |
| Web sign-in (BFF) | `shared.security` (security chains, OIDC client, session store, CSRF, `/api/auth/**`); no domain module | Phase 9: sessions in the framework tables `spring_session*` (PLAN-DATABASE §6.3h); `/me` stays in `profile` |
| Account export / deletion (§12.5) | SPIs `OwnerDataExporter` / `OwnerDataEraser` in `shared`; each module implements them; `profile` orchestrates | `owner_id` FKs with `ON DELETE RESTRICT` prove that deletion was complete (ADR-0004) |
| Error model | `shared.web` base exceptions + global `@RestControllerAdvice` | RFC 9457 Problem Details (ADR-0006) |
| Money and dates | `shared.money`, `shared.time` | `BigDecimal` + ISO 4217; `LocalDate` + `DatePrecision`; `Instant` for events |
| Clock | Injected `java.time.Clock` | No hard-coded dates in business logic (§0.4) |
| Module documentation | Spring Modulith `Documenter` → `target/spring-modulith-docs/` | Generated on every `./mvnw test`, not committed |
