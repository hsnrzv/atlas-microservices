# Implementation roadmap — atlas-backend

- Status: **Proposed 2026-11-17**, awaiting owner approval. **Phase 1 is complete and Gate 1 is met
  (2026-11-27):** the repository is public, the `main` ruleset requires both workflows, and `backend-ci` and
  `backend-container` are green on GitHub. **Phase 2 is complete and Gate 2 is met (2026-11-27)**, including BE-2.4 (GHCR publishing and auto-merged `atlas-infra` dev bump PRs). **Phase 3 is complete (2026-11-28)**: BE-3.01…BE-3.82
  merged to `main` in PR #15 with green CI; R-2 was decided 2026-12-03. **Phase 4 is complete and Gate 4 is met
  (2026-12-11)**, merged in PR #16: BE-4.1…BE-4.5 are done and e2e is green on the test stage with the
  `atlas-e2e-test` client. BE-4.6 (p95 on the test stage) passed on 2026-12-23.
  **Phase 5 is complete and Gate 5 is met (2026-12-17):** BE-5.1 (`GET /api/v1/connections`, associations) was
  merged in PR #27, and BE-5.2 records that no other read model is needed. `atlas` reads Connections from the
  backend (`atlas` #45), and the test-stage e2e suite, with its `/connections` check (`atlas` #46), is green.
  **Phase 6 is complete and Gate 6 is met (2026-12-23):** BE-6.00…BE-6.30 (finance and capacity) were merged in
  PR #29 on 2026-12-21, and the Gate 6 backend criteria are covered by tests. `atlas` builds its Money and Time
  screens on these endpoints (`atlas` #48), and the test-stage e2e suite, with its Money and Time checks
  (`atlas` #49), is green.
  **Phase 7 is complete for the backend (2026-12-23):** BE-7.00…BE-7.10 (export data endpoints) were merged in
  PR #33, and Gate 7 (backend) is met. **Phase 8 is complete for the backend (2026-12-23):** all seven domain
  extensions are merged: `career` (PR #34), then extensions 2–7, which were planned together and built in parallel
  ([phase-8/README](phase-8/README.md)): fitness #36, freelance #37, hobbies #38, property #39, relationship #40
  and trading learning #41. Gates 8.1…8.7 are met for the backend. **Phases 1–8 are closed (2026-12-23).** The
  owner decided to skip the `atlas` side of Phases 7 and 8 (export screens and extension screens): these features
  are personal, and it is still open whether they stay or the app stays generic so that users define their own
  extensions (§4.1). The endpoints stay in the API, but no screen uses them yet.
  **Phase 9, part 1 (public accounts and web sign-in through the backend)** is in
  [phase-9/bff-session.md](phase-9/bff-session.md) (BE-9.00…BE-9.09). The owner decided BFF-11…BFF-13 on
  2026-12-23 and approved BFF-1…BFF-10 on 2026-12-24. BE-9.00…BE-9.07 were merged on 2026-12-25 (PR #46), and test
  has run the BFF with `auth: true` since 2026-12-27. The exit docs are done (BE-9.09, 2026-12-28). The owner's checks on test
  passed on 2026-12-28, and the CI e2e run is green since 2026-12-29 (BE-9.08 done). Gate 9.1 is met except one
  check: a session survives a backend restart. **Owner requirement 2026-12-23:** Atlas is a public app on the web, the App Store and Google Play.
  Anyone can sign up, then sign in and sign out, so B-8 (sign-up disabled) is revised. The first working version stays
  simple:
  - Entra's hosted pages;
  - email with password;
  - no IP limit on any stage;
  - automated test-stage e2e with an e2e user.

  Account deletion is the last step before the store submission, and the legal texts come later.
- **Stages (2026-12-01):** to reduce cost there are three stages: **local** (developer machine, demo data and
  development identity), **test** and **prod** (separate Azure environments in `atlas-infra`, ADR-0011, 2026-11-30: test
  PostgreSQL B1ms, prod PostgreSQL B2s; the backend configuration is the same, only the `SPRING_DATASOURCE_*` values
  differ). `dev` and
  `staging` are retired; "staging" in older entries below means the test stage. Image bumps go to
  `environments/test`.
- Purpose: set the order in which the backend is built, phase by phase, with an explicit gate between phases and the
  cross-repository hand-offs that unblock the frontend and infrastructure.
- Maps the cross-repository phases P0–P11 in `atlas` `docs/plan/IMPLEMENTATION-ROADMAP.md` onto the existing backlog
  in [PLAN-BACKEND §14](../plan/PLAN-BACKEND.md#14-pr-sized-backlog-phases-14) (`BE-…` IDs) and
  [PLAN-DATABASE](../plan/PLAN-DATABASE.md). Those documents stay authoritative for scope and acceptance criteria;
  this one sets the order, the gates and the dependencies.
- Related: [DOMAIN-MODULES](../architecture/DOMAIN-MODULES.md), [API-CONTRACT](../architecture/API-CONTRACT.md),
  [ADR index](../adr/README.md); siblings: `atlas` `docs/implementation/roadmap.md` (frontend),
  `atlas-infra` `docs/implementation/roadmap.md` (infrastructure, `INF-…` IDs).

## 1. Working rules

- **One backlog item per PR**, small and reviewable (aim < 400 changed lines excluding generated files and
  migrations). Each PR names its backlog ID and meets the Definition of Done (`project-instruction.md` §19).
- Every PR runs `./mvnw -B verify` green with JDK 25 and Docker available (Testcontainers ITs must run, not skip).
- A phase starts only after the owner approves the previous gate. Phases overlap only where marked.
- **Exception, Phase 8 (2026-12-23):** domain extensions 2–7 are no longer built one at a time. They were planned
  together (BE-8.10…BE-8.60) and are implemented in parallel, each in its own worktree, branch and PR. Each
  extension's gate (8.2…8.7) is approved by the owner on its own PR, without waiting for another extension's gate;
  PRs merge in Flyway-range order (hobbies → fitness → freelance → property → relationship → trading learning) or
  renumber. The parallel rules (Flyway ranges, OpenAPI snapshot regeneration, per-module test classes, doc section
  ownership) are in [phase-8/README](phase-8/README.md) §2–§3.
- Contract changes go through the committed OpenAPI snapshot (`docs/api/openapi.json`, BE-3.05). A change to a
  published endpoint updates API-CONTRACT and the frontend's open questions (`atlas` frontend.md §6.5, FQ-…).
- Derived values (progress, availability, reasons, rewards) are computed here only; the frontend never recalculates
  them (R-4).
- Every endpoint is owner-scoped and covered by the cross-owner matrix (R-3, BE-3.81). The `local` development
  identity is never enabled outside `local` (B-2).
- Migrations are expand/contract and tested from the previous version (PLAN-DATABASE §10).
- Dependencies: permissive licences only; update `THIRD-PARTY-NOTICES.md` in the same PR.

## 2. Phases

### Phase 1 — Foundations (repo P1 finish)

| ID | Item | Status |
|---|---|---|
| BE-1.1…1.11 | Boot scaffold (4.1.2, now 4.2.0; Java 25), profiles, compose PostgreSQL, Flyway V1, Modulith test, IT, Docker, CI | done 2026-11-12 (local) |
| BE-1.12 | JaCoCo report in `verify`, uploaded by CI (no gate yet) | done 2026-11-26; runs in CI since 2026-11-27 |
| BE-1.13 | CycloneDX SBOM + container vulnerability scan, fail on fixable critical/high | done 2026-11-26; runs in CI since 2026-11-27: Boot-managed CycloneDX SBOM; Trivy v0.76.2 scan + image SBOM with the same pin and policy as `atlas` F2-11; scanner to be confirmed by infra INF-2.0 |
| BE-1.14 | Owner: push, dependency graph, Dependabot alerts, secret scanning with push protection, branch protection | done 2026-11-27: repository public; dependency graph on (`Dependency review` passes); Dependabot alerts and secret scanning set by the owner; ruleset `protect-main` on the default branch (PR required with conversations resolved, required checks `Maven verify (unit, modularity, Testcontainers IT)` and `Build and smoke-test image (no push)`, no force push or deletion). Private vulnerability reporting, which `SECURITY.md` relies on, enabled 2026-11-27 (no CWE requirement, 10 reports per day) |
| BE-1.15 | First green run of `backend-ci` and `backend-container` on GitHub | done 2026-11-27: both workflows green on `main` (PR #4, then #5 and #6) |

**Gate 1:** both workflows green on GitHub; branch protection requires them; SBOM and scan run in CI. **Met
2026-11-27.**

### Phase 2 — Contract alignment (no feature code)

Runs in parallel with the frontend's mock-backed shell (already delivered in `atlas`).

| ID | Item | Status |
|---|---|---|
| BE-2.1 | Review API-CONTRACT §9.1–§9.7 against the delivered frontend ports and FQ-1…FQ-22; resolve A-1…A-6 | done 2026-11-27: A-1…A-6 resolved; FQ-1…FQ-22 accepted, changed, rejected or deferred to a phase ([phase-2-contract-review.md](phase-2-contract-review.md) §1–§2); DB-2.2 enum lists agreed (§3); frontend follow-ups in §6 |
| BE-2.2 | Owner review of ADR-0004, ADR-0005, ADR-0006, B-1…B-13 and D-1…D-9 | done 2026-11-27: ADR-0004/0005/0006 accepted; B-3, B-6, B-10, D-1…D-9, A-1…A-6 and the FQ answers confirmed by the owner ([phase-2-contract-review.md](phase-2-contract-review.md) §5); B-1, B-2, B-4, B-5, B-7…B-9, B-11…B-13 keep their recommended defaults and are decided at the time in PLAN-BACKEND §13 |
| BE-2.3 | Spike (≤ 1 day, throwaway): springdoc 3.x with Boot 4.2/Jackson 3; JWT `audiences` | done 2026-11-27: springdoc 3.2.1 and `audiences` work; findings S-1…S-8 ([phase-2-contract-review.md](phase-2-contract-review.md) §4) recorded in ADR-0005/0006; branch deleted |
| BE-2.4 | Publish `main-<sha>` to GHCR (provenance, SBOM, scan) and open the bump PR to `atlas-infra` | done 2026-11-27: `backend-container` `publish` + `bump-infra-dev` green on `main`, `/licenses` in the image; `atlas-infra` ADR-0007 accepted; GitHub App configured (`ATLAS_INFRA_APP_CLIENT_ID`, `ATLAS_INFRA_APP_PRIVATE_KEY`); bump PRs auto-merge (squash) once `manifests-ci` passes (`atlas-infra` #2, #3) |

**Gate 2:** ADR-0004/0005/0006 accepted or revised; A-1…A-6 resolved and each FQ answered or deferred to a phase;
spike findings recorded. BE-2.4 may finish later (it is not on the critical path for phase 3). **Met
2026-11-27:** ADR-0004/0005/0006 accepted, A-1…A-6 and FQ done, spike recorded; BE-2.4 done the same day.

### Phase 3 — Core domain and database

Order per PLAN-BACKEND §14. Steps run in order; within a step the items are sequential.

| Step | ID(s) | Item | Unblocks | Status |
|---|---|---|---|---|
| 3.0 | BE-3.01 | `shared` module: value types, `Clock`, Jackson config | everything below | done 2026-11-28 (PR #15) |
| 3.0 | BE-3.02 | Problem Details error model and `code` catalogue | `atlas` F4-2 error mapping | done 2026-11-28 (PR #15) |
| 3.0 | BE-3.03 | Security baseline: resource server, `CurrentOwner`, `local` development identity with start-up guard | BE-4.2 | done 2026-11-28 (PR #15); security tests in `SecurityIT` |
| 3.0 | BE-3.04 | `ETag`/`If-Match`, pagination, `Idempotency-Key` component | `atlas` F4-3 against the real API | done 2026-11-28 (PR #15) |
| 3.0 | BE-3.05 | springdoc, snapshot test, `docs/api/openapi.json` | early snapshot for `atlas` F3-5 | done 2026-11-28 (PR #15) |
| 3.0 | BE-3.06 | Architecture tests and JaCoCo gates | — | done 2026-11-28 (PR #15) |
| 3.1 | BE-3.10…3.12 | Profile (JIT owner), baseline snapshot, onboarding | `atlas` onboarding flow | done 2026-11-28 (PR #15) |
| 3.2 | BE-3.20 | Life Dimensions (`ikigai` areas) | `atlas` Life Dimensions page | done 2026-11-28 (PR #15) |
| 3.3 | BE-3.30, 3.31 | Goals and node tree (bounds B-12) | `atlas` Destinations/Waypoints (critical path) | done 2026-11-28 (PR #15) |
| 3.4 | BE-3.40, 3.41 | Dependencies, unlocks, complete/reopen, audited override | `atlas` Connections, Steps | done 2026-11-28 (PR #15) |
| 3.5 | BE-3.50, 3.51 | Progress calculator and rewards | `atlas` Awards, progress display | done 2026-11-28 (PR #15) |
| 3.6 | BE-3.60…3.62 | Notes, change log, goal links | `atlas` notes, Journey history | done 2026-11-28 (PR #15) |
| 3.7 | BE-3.70, 3.71 | Timeline read model and dashboard | `atlas` My Atlas, Journey | done 2026-11-28 (PR #15); `GET /timeline`, `GET /rewards` (Awards read model), `GET /dashboard` |
| exit | BE-3.80 | `MigrationIT` from the previous version | — | done 2026-11-28 (PR #15): `MigrationIT` applies every version step by step from an empty schema and upgrades representative data from the previous version |
| exit | BE-3.81 | Cross-owner / unauthenticated security matrix for every endpoint family | — | done 2026-11-28 (PR #15): `SecurityIT` drives 401 for every operation in the snapshot, invalid tokens, and the cross-owner 404 matrix |
| exit | BE-3.82 | Publish the OpenAPI snapshot; API-CONTRACT points to it | `atlas` F3-5, F4-1 | done 2026-11-28 (PR #15): `docs/api/openapi.json` (34 paths), also uploaded by `backend-ci` as the `backend-openapi` artifact; reviewed against the `atlas` wire types (API-CONTRACT §11.1) |

**Gate 3:** PLAN-BACKEND §12 "Phase 3" criteria met: every Phase 3 endpoint in the snapshot; 401/404/400/412/428
proven per family; domain tests for nested progress, cycles, ALL/ANY and override audit; `MigrationIT` green;
coverage gates met; `ModularityTests` clean. The staging access model (R-2) is decided. **Status 2026-11-28:** the
technical criteria are met (101 unit tests, 310 integration tests including a negative test per database
constraint, JaCoCo gates, `ModularityTests`); merged to `main` in PR #15 with green CI on GitHub. R-2 decided
2026-12-03.

### Phase 4 — Frontend/backend integration

Needs Gate 3 and, for BE-4.5, infra Phase 4 (test stage).

| ID | Item | Unblocks | Status |
|---|---|---|---|
| BE-4.1 | `openapi-publish.yml`: versioned artifact per main build + breaking-change check | `atlas` F4-1 regeneration; infra INF-4.1 | done 2026-11-30 (`feat/phase-4-integration`): oasdiff 1.41.0 (Apache-2.0, SHA-256 pinned) fails PRs with breaking changes unless labelled `api-breaking-change`; main uploads `openapi-v1-<sha12>` (API-CONTRACT §11.2). Fixed the missing `Problem` schema the snapshot referenced |
| BE-4.2 | Local integration guide: `local` profile + Angular proxy + development identity | `atlas` F4-4, F4-6 | done 2026-11-30: README "Local integration with the frontend"; checked live with `atlas` on its HTTP adapters (`npm start -- --configuration production`; plain `npm start` since the frontend became HTTP-only on 2026-12-01): onboarding state, dashboard and recent progress load through the proxy. `atlas` README section on its local branch `docs/local-backend-integration` |
| BE-4.3 | `412` carries the current `ETag`; idempotent replays return the original response | `atlas` F4-3 end to end | done 2026-11-30: `PreconditionsIT` covers stale `If-Match` on goal, node, note, reward, profile and area writes, plus create/complete replays. Concurrent writes to different nodes of one goal returned spurious `412`s (shared goal version), so write endpoints now retry commit-time conflicts (`@RetryOnConcurrentWrite`, Spring Framework 7 `@Retryable`; `ConcurrentWritesIT`; API-CONTRACT §7–§8) |
| BE-4.4 | Guarded demo-data switch (B-11), local stage only | — | done 2026-11-30, local-only since 2026-12-01 (on in `application-local.yaml`, start-up fails without `local` or with `test`/`prod`): `atlas.demo-data.enabled` (`ATLAS_DEMO_DATA_ENABLED`) seeds the sample Master's goal for each new owner after registration commits, through `GoalService`/`NodeService`/`RewardService`; start-up fails with `prod`. `goals` now may depend on `profile` (event only; DOMAIN-MODULES §3) |
| BE-4.5 | Test-stage (formerly staging) readiness: JWT issuer/audience env, DB secrets, access model per R-2; e2e green | `atlas` Gate 9; infra Gate 4 | backend side done 2026-11-30; test stage live 2026-12-03 (infra INF-3.7, issuer and audience set), R-2 decided 2026-12-03 (client credentials of `atlas-e2e-test`; the backend needs only `iss` and `sub`, so app-only tokens map to one owner): start-up now fails without an issuer (outside `local`) or with an issuer but no audience (`ResourceServerGuard`); an unreachable issuer gives `500` Problem Details instead of Boot's error JSON; README "Test-stage readiness". Done 2026-12-11: the owner created `atlas-e2e-test` and `atlas` `npm run e2e:test-stage` is green on the test stage |
| BE-4.6 | Performance check: p95 < 300 ms for dashboard and a 500-node tree in the test stage | — | script done 2026-11-30 (`scripts/perf-check.sh`); local reference p95 30 ms dashboard, 20 ms tree (not the test stage). Done 2026-12-23: the owner ran it against the test stage (`ATLAS_BASE_URL=https://test.myatlas.dev`, token of the `atlas-e2e-test` client from `atlas-infra/scripts/test-token.sh`) from the allow-listed workstation; green, so both p95 values are within the 300 ms target |
| BE-4.7 | Every goal has a primary Life Dimension | `atlas` drops its nullable-area-key exception (F3-5 follow-up) | done 2026-12-13 (`feat/require-goal-life-dimension`): `POST /goals` requires `primaryAreaKey`, `PATCH` cannot clear it (`400 NotNull`), responses mark `primaryAreaKey`/`areaKey` non-null; V12 gives existing goals without one `CAREER` (promoting a `CAREER` secondary), which the frontend already displayed for them. Breaking under API-CONTRACT §10; PR labelled `api-breaking-change` (compatibility plan in §11.1) |
| BE-4.8 | Release workflow: a GitHub release `X.Y.Z` ships the image test runs to prod through a reviewed PR | infra INF-4.4 (release path), Phase 9 first prod promotion | done 2026-12-16 (`feat/release-workflow`): `release.yml` checks that test runs the release commit's image (`.github/scripts/resolve-release-image.sh`; documentation-only commits since are allowed), tags that digest `X.Y.Z` in GHCR without rebuilding (dry run must reproduce the digest) and sends `repository_dispatch` `promote-prod` to `atlas-infra`, whose `promote.yml` opens or extends the prod PR (atlas-infra ADR-0007 §2). README "Releasing to prod" |

**Gate 4:** PLAN-BACKEND §12 "Phase 4" criteria met: the frontend runs on the HTTP adapters only; e2e green in
the test stage with the agreed access model (R-2). **Met 2026-12-11:** the frontend is HTTP-only (no mock data)
since 2026-12-01, and e2e is green on the test stage with the `atlas-e2e-test` client (R-2). The p95 target
(BE-4.6) was also met on the test stage (2026-12-23).

### Phase 5 — Visualisation read models

Needs Gate 4 and the `atlas` visualisation spike: P-V1 (2026-11-15, `atlas` ADR-0004) chose native SVG/HTML
components for the Connections graph and the Journey timeline. ECharts and FullCalendar remain the defaults for any
later chart or calendar. The outline item was "read models only if BE-3.70 is insufficient". Reviewed 2026-12-17
against the `atlas` pages that use them:

| ID | Item | Unblocks | Status |
|---|---|---|---|
| BE-5.1 | `GET /api/v1/connections`: the `ASSOCIATION` entries of every non-archived goal (primary and secondary Life Dimensions with their FQ-20 weight), in the frontend's proposed `GoalConnection` shape. `kind` is extensible; `POSSIBLE_IMPACT` and `impact` (always `null` for now) are added with Phase 6 finance. It lives in `dashboard`, because Phase 6 adds `finance` data, which `goals` must not read | `atlas` `/connections` on the real backend (the last page outside F4-4); the e2e stub can go | done 2026-12-17 (PR #27): `ConnectionsService` over `GoalQueries`, `ConnectionsIT`, owner isolation in `SecurityIT`, snapshot updated (additive). API-CONTRACT §9.7b |
| BE-5.2 | Sufficiency review of BE-3.70 for the visualisations | — | done 2026-12-17: **no other read model.** Journey timeline, agenda (also the narrow-viewport "calendar") and "Not placed yet" use `GET /timeline` (precision, overlap filter, undated items; FQ-14) plus `GET /dashboard` (`today`, `nextNode`, `achievedWaypoints`). Awards use `GET /rewards` (FQ-16); My Atlas charts use dashboard `lifeBalance` and `upcomingDeadlines`. No `atlas` screen needs a chart or deadline-calendar read model yet (ADR-0004 keeps them proposed); one is added, with an ID, when a screen needs it |

**Gate 5:** every Phase 5 visualisation in `atlas` (Journey, Connections, Awards) runs on backend endpoints only.
In `atlas`, `/connections` is typed from the snapshot and the `stubConnections` e2e route is removed. The page
loads on the test stage. **Met 2026-12-17:** `atlas` #45 typed the adapter and replaced the stub (only the Phase 6
possible impact is still added in e2e, FQ-15). `npm run e2e:test-stage` with the `/connections` check (`atlas` #46)
passed on the owner's workstation against backend `main-f383042` and frontend `main-bae11f5`.

### Phase 6 — Finance and time capacity

Needs Gate 4 (met) and PLAN-DATABASE §6.3. Planned in detail 2026-12-18 against `project-instruction.md` §6.1,
§7.2–§7.4, §12.4 and the Phase 6 exit criteria. Two new modules, `finance` and `capacity` (DOMAIN-MODULES §2),
which read goals only through `GoalQueries`. Delivered as one PR with one commit per item.

| ID | Item | Status |
|---|---|---|
| BE-6.00 | Prerequisites: `GoalQueries` goal and node lookups (plus the goal's weekly effort estimate), the `GoalNodesDeleted` event, and one shared JDBC idempotency store and purge for all modules | done: `GoalQueries` lookups, `GoalNodesDeleted`, shared idempotency store |
| BE-6.01 | Financial baseline: income sources, recurring expenses and saving positions (V13); `GET`/`PUT /finance/baseline` (one versioned aggregate, `If-Match` on `PUT`) | done: V13, `BaselineIT` |
| BE-6.02 | Goal financial impacts (V14): create (`Idempotency-Key` required), list (filters `goalId`, `state`, `category`), get, `PATCH`, `DELETE`; `CUSTOM` schedules; confidence range; goal/node references checked through `GoalQueries`; clean-up on goal and node deletion | done: V14, `ImpactsIT` |
| BE-6.03 | `POST /finance/goal-impacts/{impactId}/realize`: creates or links the actual baseline item (`origin_impact_id`), so the impact is never counted twice | done: `RealizeIT` |
| BE-6.04 | Scenarios (V15): named sets of selected impacts with assumption notes; list, create, get, `PUT`, `DELETE` | done: V15, `ScenariosIT` |
| BE-6.05 | `GET /finance/projections`: deterministic monthly projection per currency (§7.3 formula), with every input, its per-month amounts and the exclusion reasons | done: `ProjectionCalculatorTest`, `ProjectionIT` (degree and move examples) |
| BE-6.06 | Projection snapshots (V16): store a projection with its inputs and calculation version (§12.4); create, list, get, delete | done: V16, `SnapshotsIT`; the latest 12 per owner and scenario are kept |
| BE-6.07 | Onboarding `financial-baseline` step (B-10) applies the baseline through `FinanceOnboarding` | done: `OnboardingIT`; error fields point into the step payload |
| BE-6.10 | Weekly availability (V17): `GET`/`PUT /capacity/availability`, per weekday or weekly total, versioned by `effectiveFrom` | done: V17, `CapacityIT` |
| BE-6.11 | Personal time commitments (V18): `/capacity/commitments[/{commitmentId}]` CRUD | done: V18, `CapacityIT` |
| BE-6.12 | Time plans per goal and node (V19): `GET`/`PUT /capacity/plans/{goalId}`; clean-up on goal and node deletion | done: V19, `CapacityIT` |
| BE-6.13 | `GET /capacity/summary?weekOf=`: available, committed, free and planned minutes with explainable conflicts; nothing is rescheduled | done: `CapacityIT`; published `CapacityQueries` |
| BE-6.20 | Dashboard `moneySnapshot` (current month) and `timeCapacity` (current week) | done: published `FinanceQueries`; `DashboardIT`. `moneySnapshot` is `null` without figures in the month, `timeCapacity` without availability, commitments or plans. Filling the `type: null` placeholders is breaking for oasdiff; PR labelled `api-breaking-change` (API-CONTRACT §11.1) |
| BE-6.21 | `GET /connections` `POSSIBLE_IMPACT` entries with `impact` details (FQ-15) | done: `ConnectionsIT`; one entry per impact on `FINANCE`, `verified` once `COMMITTED` or `REALIZED`; `impact` is the new `ConnectionImpact` schema (same label) |
| BE-6.30 | Exit: owner isolation in `SecurityIT`, the Gate 6 examples as an IT, `MigrationIT`, docs | done: finance owner isolation in `SecurityIT`, Gate 6 baseline check in `ProjectionIT`, finance rows in the `MigrationIT` upgrade, docs |

**Gate 6 (backend):** the degree example (EUR 1,000 over 2.5 years on a `CUSTOM` schedule) and a move/rental
scenario are modelled through the API without changing the actual baseline; every projection figure is traceable
to its listed inputs; capacity conflicts are explained; every new endpoint is in the snapshot with 401, owner
isolation and precondition tests; `MigrationIT`, `ConstraintCoverageIT` and `ModularityTests` are green. The finance
and capacity screens are `atlas` work. **Met for the backend 2026-12-18**, merged in PR #29 on 2026-12-21: `ProjectionIT` models both
examples and checks the baseline is unchanged; every projection input lists its per-month amounts or exclusion
reason; `CapacityIT` covers the conflict messages; `SecurityIT` covers the new endpoints; the full `./mvnw verify`
is green. **Met 2026-12-23:** `atlas` reads Money and Time from these endpoints (#48; visual and performance coverage
in #50), and `npm run e2e:test-stage` with the Money and Time checks (`atlas` #49) passed on the owner's
workstation against backend `main-ca1e197` and frontend `main-781aee7`.

### Phase 7 — Export data endpoints

Needs Phases 5–6 (both met). Planned in detail 2026-12-23 against `project-instruction.md` §14 and the Phase 7 exit
criteria. One new read-only module, `export` (DOMAIN-MODULES §2), which reads `goals`, `ikigai`, `profile` and
`finance` only through their published queries. The backend serves filtered, presentation-ready data; rendering
to PNG, PDF or SVG stays in the client (§14.3). No migration is needed. Account export (data portability) is a
separate Phase 9 feature. Delivered as one PR with one commit per item.

| ID | Item | Status |
|---|---|---|
| BE-7.00 | Prerequisites: `GoalQueries.notes` (notes of the owner's goals and nodes), `NoteFormat` published, the `export` module | done: `GoalReadModels.notes`, `ModularityTests` |
| BE-7.01 | `GET /api/v1/exports/roadmap`: selection by `goalId` and `areaKey`, `from`/`to` range, `detailLevel` (`OVERVIEW`, `KEY_MILESTONES`, `DETAILED`), and the opt-in flags `includeRewards`, `includeNotes` and `includeFinancialImpacts`. The `context` carries locale, timezone, week start, theme and the labels and colour tokens of the areas used | done: `ExportsIT`. Cancelled and skipped nodes are never exported; hidden nodes are counted in `omittedNodeCount`, and nodes are re-parented to their nearest exported ancestor |
| BE-7.02 | `GET /api/v1/exports/calendar`: goal deadlines and the chosen node types (default `MILESTONE`, `CHECKPOINT`) grouped by month; default range is the current month plus 12 months, at most 60 months | done: `ExportsIT`. An entry lies in the month of its latest possible day; `day` is set only for day and approximate precision |
| BE-7.10 | Exit: owner isolation in `SecurityIT`, snapshot, docs | done: `SecurityIT`, snapshot updated (additive), API-CONTRACT §9.9a |

**Gate 7 (backend):** the calendar export contains only key deadlines (goal targets, milestones and checkpoints
unless other node types are asked for); private notes, rewards and financial details are left out (`null`)
unless explicitly selected; selection, detail level and date range behave as documented; every new endpoint is in
the snapshot with 401 and owner-isolation tests; `ModularityTests` is green. The export screens and renderers are
`atlas` work. **Met for the backend 2026-12-23**, merged in PR #33 with green CI: `ExportsIT` covers the
key-deadline calendar, the private-detail opt-ins, selection, detail level and the date-range defaults and limits;
`SecurityIT` covers 401 and owner isolation for both endpoints. The `atlas` export screens and renderers are
skipped by the owner (2026-12-23, see the status above), so Gate 7 is closed with the backend criteria only.

### Phase 8 — Domain extension modules (career first, then 2–7 in parallel)

Needs Gate 6 (met). Planned 2026-12-23 against `project-instruction.md` §2.2, §6.2, §12.2 and §18 Phase 8, which
set the order: 1 professional development (`career`), 2 hobbies, 3 fitness, 4 freelance, 5 property,
6 relationship, 7 trading learning. Each extension is its own module with the prefix from DOMAIN-MODULES §1,
depends only on `shared` and the published APIs of `goals` (and, where needed, `finance`/`capacity`), and must
not become a second goal system: plans and milestones are goals and nodes, money is finance goal impacts, time is
capacity plans. Each module is one PR with its own exit gate. `career` was planned when it started; extensions
2–7 were planned together on 2026-12-23 to catch overlaps early and are built in parallel (§1 exception). Ran in
parallel with Phase 7 (export), which needed no migration, so `career` keeps V20–V22. The Phase 7 exports cover
goals and nodes only; extension data is not exported.

**Extension 1 — `career` (professional development):**

| ID | Item | Status |
|---|---|---|
| BE-8.00 | Plan: bounded context, tables (§12.2 future career tables folded into five), API and goal/finance/capacity links in DOMAIN-MODULES, API-CONTRACT §9.10 and PLAN-DATABASE §6.3a | done |
| BE-8.01 | Career profile (V20): `GET`/`PUT /career/profile` (current and target role, transition goal, notes; `If-Match`, `"0"` before the first write) | done: V20, `CareerIT` |
| BE-8.02 | Skills and self-assessments (V21): `/career/skills[/{skillId}]` CRUD, `POST …/assessments`, `DELETE …/assessments/{assessmentId}`; current level and gap derived from the latest assessment | done: V21, `CareerIT` |
| BE-8.03 | Learning items (V22): books, courses, articles, videos, certifications, practice projects with user-supplied link, status, target date, cost estimate (information only) and the skills they build; filters `goalId`, `kind`, `status`, `skillId` | done: V22, `CareerIT` |
| BE-8.04 | Goal links: references checked through `GoalQueries` (unknown → `404`, new link to an archived goal → `422`); `GoalDeleted`/`GoalNodesDeleted` clear them in the deleting transaction | done: `CareerIT` |
| BE-8.09 | Exit: owner isolation in `SecurityIT`, `CareerConstraintsIT`, snapshot, docs | done: `SecurityIT` (career operations and references), `CareerConstraintsIT`, `ConstraintCoverageIT`, snapshot |

**Gate 8.1 (career):** a career transition is modelled as a goal with nodes, and the profile, skills and learning
items link to it without duplicating goals, money or time; deleting the goal or nodes keeps the career records and
clears the links; every new endpoint is in the snapshot with 401, owner isolation and precondition tests;
`ConstraintCoverageIT`, `ModularityTests` and `LayeringTests` are green. The career screens are `atlas` work.
**Met for the backend 2026-12-23** (full `./mvnw verify` green); merged in PR #34.

**Extensions 2–7 (parallel, planned 2026-12-23):** shared rules, conflict avoidance and the cross-module overlap
decisions O-1…O-11 are in [phase-8/README](phase-8/README.md); each module's items, tables and API are in its plan
file. Status here is updated by the integration session (main checkout) after each merge, not by the module
sessions.

| ID | Item | Status |
|---|---|---|
| BE-8.0P | Parallel prep: `AbstractOwnerIsolationIT` and `@NotViolable` test infrastructure (career moved to `CareerSecurityIT` and annotations on `CareerConstraintsIT`), pre-written rows and sections per extension in the shared docs, worktrees | done 2026-12-23 |
| BE-8.10…8.19 | Extension 2 `hobbies` — [plan](phase-8/hobbies.md); V80–V82 (renumbered from V23–V29) | done 2026-12-23 (PR #38); Gate 8.2 met |
| BE-8.20…8.29 | Extension 3 `fitness` — [plan](phase-8/fitness.md); V30–V34 | done 2026-12-23 (PR #36); Gate 8.3 met |
| BE-8.30…8.39 | Extension 4 `freelance` — [plan](phase-8/freelance.md); V40–V43 | done 2026-12-23 (PR #37); Gate 8.4 met |
| BE-8.40…8.49 | Extension 5 `property` — [plan](phase-8/property.md); V90–V92 (renumbered from V50–V59) | done 2026-12-23 (PR #39); Gate 8.5 met |
| BE-8.50…8.59 | Extension 6 `relationship` — [plan](phase-8/relationship.md); V100–V101 (renumbered from V60–V69) | done 2026-12-23 (PR #40); Gate 8.6 met |
| BE-8.60…8.69 | Extension 7 `tradinglearning` — [plan](phase-8/trading-learning.md); V110–V113 (renumbered from V70–V79) | done 2026-12-23 (PR #41); Gate 8.7 met |

**Gates 8.2…8.7:** one per extension, as written at the end of each plan file (§6). Common to all: the extension
links to goals without duplicating goals, money or time; deleting the goal or nodes keeps its records and clears the
links; every new endpoint is in the snapshot with 401, owner isolation and precondition tests;
`ConstraintCoverageIT`, `ModularityTests` and `LayeringTests` are green. Each gate is approved on its own PR.
**Met for the backend 2026-12-23:** each extension merged with green CI in the Flyway order (fitness, freelance,
hobbies, property, relationship, trading learning), and `backend-ci` on `main` after the last merge
(`d8dfb30`) runs every module's `…IT`, `…ConstraintsIT` and `…SecurityIT` together with `ConstraintCoverageIT`,
`MigrationIT`, `ModularityTests` and `LayeringTests`. The extension screens in `atlas` are skipped by the owner
(2026-12-23), so Phase 8 is closed with the backend gates only.

### Phase 9 — Web sign-in, account and production readiness

Phase 9 is planned in parts. Part 1 covers public sign-up and web sign-in and sign-out through the backend (BFF). It
answers FQ-22 and implements ADR-0005 §3. Sign-up, sign-in and password reset use Entra's hosted, Atlas-branded pages
(B-8 revised 2026-12-23). The detailed plan is [phase-9/bff-session.md](phase-9/bff-session.md): design, API
contract, decisions BFF-1…BFF-13, tests, hand-offs and risks. Part 1 is delivered as one PR (`feat/phase-9-bff-session`)
with one commit per item. Flyway V120–V129 are reserved for Phase 9.

| ID | Item | Status |
|---|---|---|
| BE-9.00 | Plan, owner decisions BFF-1…BFF-13, and a local framework check (JSON session attributes with `SecurityJacksonModules`, Spring Session JDBC on Flyway tables, stub OIDC provider); `prompt=create` checked in the test tenant | done 2026-12-24: decisions approved, local check green (findings in the plan §4a); the test-tenant checks move to BE-9.08 |
| BE-9.01 | Owner key: configurable subject claim (`oid` on test and prod, so web and native map to one owner); `AuthenticatedSubject` for JWT and OIDC users | done 2026-12-24 |
| BE-9.02 | Spring Session JDBC: V120 `spring_session*` (project naming, `jsonb` attributes), session cookie `__Host-atlas-session` | done 2026-12-24 |
| BE-9.03 | Two filter chains (bearer stateless, browser session) and CSRF (`XSRF-TOKEN` cookie, header-only token, new code `CSRF_REJECTED`) | done 2026-12-24 |
| BE-9.04 | `GET /api/auth/login?returnTo=` and `GET /api/auth/signup?returnTo=` (`prompt=create`), Authorization Code with PKCE, callback `/api/auth/login/oauth2/code/oidc`, `authError` redirects, start-up guard | done 2026-12-24 |
| BE-9.05 | `GET /api/v1/me` → `{displayName}` (in `profile`; snapshot, additive) | done 2026-12-24 |
| BE-9.06 | `POST /api/auth/logout` → `200 {logoutUrl}` (RP-initiated logout at Entra) | done 2026-12-24 |
| BE-9.07 | Session lifetime (idle 30 min, absolute 12 h, pre-login 10 min) and security event logs | done 2026-12-24 |
| BE-9.08 | Configuration, README, infra hand-off, and verification on the test stage | README "Configuration" and "Sign-in (BFF)" done 2026-12-28; infra hand-off done (`atlas-infra` #75, test runs the BFF since 2026-12-27); external checks on test green (`prompt=create`, PKCE, cookies, CSRF, logout; plan §4a). owner's checks on test passed 2026-12-28 (sign-up, `/me`, CSRF, Entra logout, same data, password reset, bearer script, `oid` = `sub`; plan §4a). The first `atlas` CI e2e run failed only at sign-out, on Entra's "Pick an account": the backend now sends `logout_hint` (`login_hint` claim, `atlas-infra` #79) and the teardown handles the picker (`atlas` #58). Done 2026-12-29: `e2e-test-stage.yml` green, `login_hint` claim on, sign-out returns to `/sign-in` without the picker |
| BE-9.09 | Exit: ADR-0005 amendment, API-CONTRACT, PLAN-BACKEND, PLAN-DATABASE, DOMAIN-MODULES | done 2026-12-28 (ADR-0005 "Amendment 2026-12-28", API-CONTRACT §9.0 and `CSRF_REJECTED`, PLAN-BACKEND §4.5/§4.8/§10/B-8/R-2, PLAN-DATABASE §6.3h/§9/§11, DOMAIN-MODULES, migration README V120). Gate 9.1 waits for a green CI e2e run (BE-9.08) |
| BE-9.10…9.19 | Account export and deletion (covers every table that exists then; deletion also ends sessions and deletes the Entra user). **Required by the App Store and Google Play**: the last step before the first store submission (owner, 2026-12-23) | to plan (needs the §4.1 Phase 7/8 decision) |
| BE-9.20…9.29 | Migrate-only mode for the PreSync Job and the two database roles (B-7, infra ADR-0008) | to plan |
| BE-9.30…9.39 | Tracing and metrics export | to plan |
| BE-9.40…9.49 | Threat model, production Entra configuration and the first prod release | to plan |

**Gate 9.1 (public web sign-up, sign-in and sign-out):** met 2026-12-29 except the restart check (plan §9). On the test stage, a new user creates an account from the
`/sign-in` page on Entra's branded pages, with no admin step. The user lands in onboarding, signs out, and signs in
again to the same data. The `atlas` test-stage e2e suite runs in GitHub Actions as the e2e user, covering `/sign-in`
and sign-out. The browser holds only the session and `XSRF-TOKEN` cookies, no token is in browser storage, and the session row holds no access or refresh token. `/me` returns the display name.
Writes without the CSRF header get `403`, and logout ends both the backend and Entra sessions. The bearer e2e path
is unchanged, sessions survive a restart, and `atlas` runs with `auth: true` against test. The later gates are
written when their parts are planned.

### Phases 6–11 — Outline

IDs are assigned when a phase is planned in detail (one PR per item, as above).

| Phase | Backend work | Depends on |
|---|---|---|
| 6 | Done 2026-12-23 (BE-6.00…BE-6.30 above, PR #29; Gate 6 met): `finance` (baseline, impacts, realise, scenarios, projection, snapshots) and `capacity`; onboarding financial step (B-10); dashboard tiles; `POSSIBLE_IMPACT` entries in `GET /connections` (FQ-15) | Gate 4; PLAN-DATABASE §6.3 |
| 7 | Closed 2026-12-23 (BE-7.00…BE-7.10 above, PR #33; Gate 7 backend met; `atlas` export screens skipped by the owner): `export` module, `GET /exports/roadmap` and `GET /exports/calendar` | Phases 5–6 |
| 8 | Closed 2026-12-23 (Gates 8.1…8.7 met; `atlas` extension screens skipped by the owner): `career` (BE-8.00…BE-8.09, PR #34); hobbies, fitness, freelance, property, relationship and trading learning planned together and built in parallel (BE-8.10…BE-8.69, PRs #36–#41, [phase-8](phase-8/README.md)) | Phase 6 |
| 9 | Part 1 (BE-9.00…BE-9.09 above, [phase-9/bff-session.md](phase-9/bff-session.md); code merged 2026-12-25, PR #46; on test since 2026-12-27; owner's checks passed 2026-12-28, CI e2e green 2026-12-29; Gate 9.1 met except the restart check): public self-service sign-up (B-8 revised), BFF login and sign-up under `/api/auth/**`, `GET /api/v1/me`, logout and CSRF cookie (answers FQ-22), Spring Session JDBC tables. Still to plan: production Entra External ID; account export/deletion; migrate-only mode for the PreSync Job (infra ADR-0008); tracing/metrics export; threat model | Gate 4; infra Phase 9 (INF-9.1) | self-service sign-up (B-8 revised), BFF login and sign-up under `/api/auth/**`, `GET /api/v1/me`, logout and CSRF cookie (answers FQ-22), Spring Session JDBC tables. Still to plan: production Entra External ID; account export/deletion; migrate-only mode for the PreSync Job (infra ADR-0008); tracing/metrics export; threat model | Gate 4; infra Phase 9 (INF-9.1) |
| 10 | Native auth support (CORS/bearer) for Capacitor builds | Phase 9 |
| 11 | `ai` module (dry-run suggestions, audit, apply through use cases) | Phase 9 |

## 3. Cross-repository hand-offs

| Backend delivers | Unblocks |
|---|---|
| BE-1.13 scanner choice | One shared scanner across repositories (`atlas` F2-11 uses Trivy); infra ADR-0007 |
| BE-2.1 reviewed contract | Phase 3 start; answers to `atlas` FQ-1…FQ-21 |
| BE-2.4 GHCR publishing | infra INF-2.2, INF-3.7 (`atlas-dev` runs a real backend image) |
| BE-3.05 / BE-3.82 OpenAPI snapshot | `atlas` F3-5 (client spike), F4-1 (typed client) |
| BE-3.0x…3.7x endpoints + BE-4.2 | `atlas` F4-4 (flows wired), F4-6 (e2e on the full stack) |
| BE-4.1 `openapi-publish` | infra INF-4.1 |
| BE-4.5 staging readiness | `atlas` Gate 9; infra Gate 4 |
| BE-5.1 `GET /connections` | `atlas` wires `/connections` with generated types and drops the `stubConnections` e2e route (Gate 5) |
| BE-4.8 release workflow | infra INF-4.4: a release requests the prod promotion PR (`repository_dispatch` `promote-prod`) |
| Phase 6 finance, capacity, dashboard tiles and `POSSIBLE_IMPACT` entries | `atlas` finance and capacity screens, the onboarding financial step, the dashboard money and time tiles, `ConnectionImpact` from generated types (drops the e2e possible-impact stub) |
| Phase 7 `GET /exports/roadmap` and `/exports/calendar` | `atlas` export screens and client-side renderers (PNG, PDF, SVG) on generated types; skipped by the owner 2026-12-23 (§4.1) |
| Phase 8 `career` endpoints (API-CONTRACT §9.10) | `atlas` professional-development screens (profile, skills with levels, learning items) from generated types; skipped by the owner 2026-12-23 (§4.1) |
| Phase 8 extensions 2–7 (API-CONTRACT §9.11–§9.16), each on its own merge | `atlas` screens per extension from generated types; skipped by the owner 2026-12-23 (§4.1) |
| Phase 9 BFF (FQ-22, BE-9.04…BE-9.06) | `atlas` sets `auth: true` (the F4-5 client is ready and off by default). It adds a public `/sign-in` page ("Create account", "Sign in", privacy and terms links) and a sign-out button. It signs out through `logoutUrl`, handles `?authError=` and `403 CSRF_REJECTED`, and does not sign in again automatically after sign-out ([bff-session §7](phase-9/bff-session.md#7-cross-repository-hand-offs)) |
| Phase 9 BFF configuration (BE-9.08) | infra INF-9.1: user flow with sign-up enabled (display name collected) and Atlas branding; e2e user (owner); test NSG open to the Internet (INF-9.11); Ingress rate limits on `/api/auth/**`; test overlay: web client ID, client issuer, `ATLAS_SECURITY_SUBJECT_CLAIM=oid`, ExternalSecret `atlas-backend-oidc` (Key Vault `atlas-web-client-secret`). Done for test 2026-12-27 (`atlas-infra` #75); optional ID-token claim `login_hint` for sign-out without the account picker (`atlas-infra` #79, owner step); prod repeats this in its own tenant |

**Critical path:** BE-2.2 / BE-2.1 → BE-3.0x → BE-3.3x → BE-3.82 → `atlas` F4-1 → F4-6 → staging e2e
(BE-4.5 with infra Phase 4).

## 4. Decisions

Accepted: ADR-0001, ADR-0002 (modular monolith), ADR-0003 (PostgreSQL/Flyway/JPA), ADR-0007/0008 (Java 25,
Boot 4.x, Maven Wrapper); identity provider Microsoft Entra External ID (B-1, 2026-11-12).

### 4.1 Open decisions to settle before the phase that needs them

| Decision | Recommended default | Needed by |
|---|---|---|
| ADR-0004 schema strategy, ADR-0005 authentication, ADR-0006 REST/OpenAPI | Accepted by the owner 2026-11-27 (BFF session in Phase 9) | Gate 2 (met) |
| Image scanner (BE-1.13) | Trivy (Apache-2.0), same version and policy as `atlas` — in CI since 2026-11-27; confirm at infra INF-2.0 | INF-2.0 |
| Test access before Phase 9 (R-2) | **Decided 2026-12-03:** test allow-listed (NSG) plus the test-only confidential client `atlas-e2e-test` (client credentials; `atlas-infra/scripts/test-token.sh`) | done |
| Breaking-change check tool (BE-4.1) | **Decided 2026-11-30:** oasdiff (Apache-2.0, OpenAPI 3.1), release binary pinned by SHA-256 | done |
| Migration execution (B-7, infra ADR-0008) | Start-up Flyway until Phase 9, then PreSync Job | Phase 9 |
| Web sign-in design BFF-1…BFF-13 (owner key `oid`, no tokens kept, session lifetime, `jsonb` session format, header-only CSRF, logout JSON, failure redirect, OpenAPI scope, pre-login sessions, start-up guards, hosted sign-up pages, email with password at launch, account deletion including the Entra user) | **Decided** (BFF-11…13 on 2026-12-23, BFF-1…10 on 2026-12-24) as in [phase-9/bff-session.md §4](phase-9/bff-session.md#4-decisions-for-the-owner-recommended-defaults); recorded in the ADR-0005 amendment | done |
| Phase 7/8 personal features (2026-12-23): keep the `export` module and the seven extension modules, or replace the extensions with generic user-defined extensions | Open (owner). Until then the modules stay and are covered like any other module; the frontend skips them | Phase 9 account export and deletion, which must cover every table that exists then |

## 5. Risks

See PLAN-BACKEND §11 for the full list. The ones that drive this order:

- **R-2 (High/High):** test e2e needs authentication before the Phase 9 IdP work. Decided 2026-12-03 (see
  decisions above); the owner created the client registration (`atlas-infra` azure-environments runbook, step 14)
  and e2e is green on the test stage (2026-12-11).
- **R-1:** Boot 4.x / Jackson 3 ecosystem gaps (springdoc). BE-2.3 de-risks before BE-3.05.
- **R-7:** Testcontainers ITs skipped without Docker. CI asserts the IT reports exist.
- **R-8:** over-engineering for one user. Gates and the PR-sized backlog keep scope tight.
