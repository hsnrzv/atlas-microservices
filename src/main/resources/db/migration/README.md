# Flyway migrations

All schema changes for the `atlas` PostgreSQL schema live here. Hibernate only **validates**
(`spring.jpa.hibernate.ddl-auto=validate`); it never creates or alters tables.

## Rules

1. **Naming:** `V<version>__<module>_<short_description>.sql`, e.g. `V3__goals_create_goal.sql`.
   Versions are plain increasing integers (`V2`, `V3`, ...). Use the owning module name as the first
   word of the description. Repeatable migrations (`R__...`) are reserved for views/functions and need a
   reviewer's explicit approval.
2. **Never edit an applied migration.** Once a migration is merged to `main` it is immutable (Flyway
   validates checksums on start-up). Fix mistakes with a new migration.
3. **One concern per migration**, owned by one module. Do not mix DDL for several modules.
4. **Forward-compatible (expand/contract) changes only.** The previous application version must keep
   working against the new schema during a rolling deployment:
   1. *Expand*: add nullable columns / new tables / new indexes.
   2. Deploy code that reads and writes both shapes.
   3. Backfill in a separate migration if needed.
   4. Switch reads and writes to the new shape.
   5. *Contract*: drop old structures in a later release.
5. **Conventions** (details in `docs/plan/PLAN-DATABASE.md` §4): unqualified table names (Flyway sets
   `search_path` to `atlas`); `snake_case`; tables prefixed with the owning module; UUID primary keys;
   `NUMERIC(19,4)` for money with an ISO 4217 `VARCHAR(3)` currency column
   (`CHECK (currency ~ '^[A-Z]{3}$')`); `DATE` for business dates, `TIMESTAMPTZ` for instants;
   `created_at`, `updated_at`, `version` on aggregate roots; `owner_id` on every aggregate root; enums
   as `VARCHAR` + `CHECK` (no PostgreSQL enum types); named constraints (`pk_`, `fk_`, `uq_`, `ux_`,
   `ck_`, `ix_`).
6. **No cross-module foreign keys** except to the identity owner table once it exists (see ADR-0004).
7. **No data, secrets or personal sample data** in migrations. Seed reference data only when it is part
   of the product (for example the seven Life Dimension keys) and keep it idempotent.
8. **Test every migration**: `./mvnw verify` applies all migrations to a fresh PostgreSQL 18 container.

## Applied migrations

| Version | Purpose |
|---|---|
| `V1__baseline.sql` | Documents the `atlas` schema conventions. No tables. |
| `V2__profile_create_app_user.sql` | `profile_app_user` (owner per issuer + subject), `profile_preferences`, `profile_personal_context`. |
| `V3__profile_create_baseline_snapshot.sql` | `profile_baseline_snapshot`: immutable JSONB snapshots (D-7). |
| `V4__onboarding_create_progress.sql` | `onboarding_progress` and `onboarding_step` (step keys of DB-2.2). |
| `V5__ikigai_create_area.sql` | `ikigai_area`: the owner's seven Life Dimensions (label, colour, order, hidden, focused). |
| `V6__goals_create_goal.sql` | `goal` and `goal_ikigai_area` (primary + secondary Life Dimensions). |
| `V7__goals_create_node.sql` | `goal_node`: the goal plan tree (stages, waypoints, tasks). |
| `V8__goals_create_dependency.sql` | `goal_node_dependency` and `goal_lock_override` (FQ-11, FQ-12). |
| `V9__goals_create_reward_note.sql` | `goal_reward` (goal or node) and `goal_note`. |
| `V10__goals_create_link_change_log.sql` | `goal_link` (goal links, FQ-15) and `goal_change_log` (history). |
| `V11__goals_create_idempotency_key.sql` | `goal_idempotency_key`: stored responses for `Idempotency-Key` (API-CONTRACT §8). |
| `V12__goals_backfill_primary_area.sql` | Gives every goal without a primary Life Dimension `CAREER` (promotes a `CAREER` secondary); `primaryAreaKey` is required from now on. |
| `V13__finance_create_baseline.sql` | `finance_baseline` (root, version = baseline ETag), `finance_income_source`, `finance_expense`, `finance_saving_position` (project-instruction §6.1). |
| `V14__finance_create_goal_impact.sql` | `finance_goal_impact` (planned money effects of a goal, §7.2), `finance_goal_impact_schedule_item` (CUSTOM due amounts), origin FKs from baseline items to their realised impact, `finance_idempotency_key`. |
| `V15__finance_create_scenario.sql` | `finance_scenario` (named selection with assumption notes, unique name per owner ignoring case) and `finance_scenario_impact` (composite owner FKs, removed with the impact). |
| `V16__finance_create_projection_snapshot.sql` | `finance_projection_snapshot` (immutable projection result and inputs as JSONB with calculation version; scenario link set to NULL when the scenario is deleted; latest 12 per owner and scenario kept by the service). |
| `V17__capacity_create_availability.sql` | `capacity_availability` (per-owner root, version) and `capacity_weekly_availability` (weekly total or per-weekday minutes from `effective_from`). |
| `V18__capacity_create_time_commitment.sql` | `capacity_time_commitment`: weekly (optionally on one weekday) or one-time commitments that use up available time. |
| `V19__capacity_create_time_plan.sql` | `capacity_goal_plan` (per-goal root, version; logical `goal_id`) and `capacity_time_plan` (planned minutes per week for the goal or a node over a period). |
| `V20__career_create_profile.sql` | `career_profile`: one per owner, current and target role, the transition goal (logical `goal_id`) and notes. |
| `V21__career_create_skill.sql` | `career_skill` (name unique per owner ignoring case, target level 1–5, logical goal/node link) and `career_skill_assessment` (dated self-assessments, CASCADE with the skill). |
| `V22__career_create_learning_item.sql` | `career_learning_item` (books, courses, certifications, practice projects…: status, link, target date, cost estimate, logical goal/node link) and `career_learning_item_skill` (owner-checked composite FKs to the item and the skill). |

## Phase 8 extensions 2–7 (implemented, built in parallel)

Each extension owns one version range and adds its rows under its own heading only
(`docs/implementation/phase-8/README.md`). Ranges merge in this order; a PR that merges out of order renumbers
into the next free range above the highest version on `main` (`V80`+), because Flyway runs without `outOfOrder`.

### hobbies (V23–V29, renumbered to V80–V82)

Merged after fitness and freelance, so the migrations moved into the next free range above them.

| Version | Purpose |
|---|---|
| `V80__hobbies_create_hobby.sql` | `hobby`: name unique per owner ignoring case, priority, status, desired outcome, target level 1–5, sessions per week, time windows, logical goal/node link, notes. |
| `V81__hobbies_create_level_assessment.sql` | `hobby_level_assessment`: dated self-assessed levels 1–5 (owner-checked composite FK, CASCADE with the hobby). |
| `V82__hobbies_create_practice_session.sql` | `hobby_practice_session`: practice date, minutes 1–1440 and note (owner-checked composite FK, CASCADE with the hobby). |

### fitness (V30–V39)

| Version | Purpose |
|---|---|
| `V30__fitness_create_profile.sql` | `fitness_profile`: one per owner, sessions per week today and as target, self-assessed strength, rest days, logical goal/node link, notes. |
| `V31__fitness_create_metric.sql` | `fitness_metric`: tracked metrics (name unique per owner ignoring case, kind, fitness-local unit, direction, optional target, logical goal/node link). |
| `V32__fitness_create_metric_entry.sql` | `fitness_metric_entry`: dated values of a metric (immutable, owner-checked composite FK, CASCADE with the metric). |
| `V33__fitness_create_training_session.sql` | `fitness_training_session`: logged sessions (date, kind, title, 1–1440 minutes, perceived effort 1–10). |
| `V34__fitness_create_product_note.sql` | `fitness_product_note`: supplement, equipment and nutrition notes with status and an information-only cost with frequency. |

### freelance (V40–V49)

| Version | Purpose |
|---|---|
| `V40__freelance_create_profile.sql` | `freelance_profile`: one per owner (`ux_freelance_profile_owner`), target monthly side income and date, desired project count (1–100) and types, logical goal/node link, notes. |
| `V41__freelance_create_project.sql` | `freelance_project`: pipeline stage (`LEAD`…`LOST`), `closed_on` exactly for `COMPLETED`/`LOST`, free-text client label and kind, information-only estimated value, expected dates (`end >= start`), logical goal/node link; `uq_freelance_project_owner_id_id` is the target of the composite FKs of V42/V43. |
| `V42__freelance_create_time_entry.sql` | `freelance_time_entry`: minutes (1–1440) on a day for one project of the same owner (`fk_freelance_time_entry_project` on (`owner_id`, `project_id`), `ON DELETE CASCADE`), optional note. |
| `V43__freelance_create_project_income.sql` | `freelance_project_income`: links a project to the finance `INCOME` goal impacts it earns (`impact_id` is a logical reference, no FK across modules); PK (`project_id`, `impact_id`), cascades with the project, `ux_freelance_project_income_impact` (one project per impact). |

### property (V50–V59, renumbered to V90–V92)

Merged after hobbies took V80–V82, so the migrations moved into the next free range above them.

| Version | Purpose |
|---|---|
| `V90__property_create_candidate.sql` | `property_candidate`: a property the owner considers (stage, currency, price, area, rent, vacancy, estimate date, logical goal/node link); information only, never part of finance. |
| `V91__property_create_cost_item.sql` | `property_cost_item`: one-time, monthly or yearly costs of a candidate (owner-checked composite FK, CASCADE). |
| `V92__property_create_financing_option.sql` | `property_financing_option`: loan options of a candidate (principal, interest, term, annuity or interest only; at most one selected). |

### relationship (V60–V69, renumbered to V100–V101)

Merged after property took V90–V92, so the migrations moved into the next free range above them.

| Version | Purpose |
|---|---|
| `V100__relationship_create_living_plan.sql` | `relationship_living_plan`: a planned change of living arrangement (current/target arrangement, target date, status, logical goal/node link, notes); sensitive, no data about other people. |
| `V101__relationship_create_plan_requirement.sql` | `relationship_plan_requirement`: the plan's ordered requirements (text, category, met), owner-checked composite FK, CASCADE with the plan. |

### trading learning (V70–V79, renumbered to V110–V113)

Merged after relationship took V100–V101, so the migrations moved into the next free range above them.

| Migration | Content |
|---|---|
| `V110__tradinglearning_create_topic.sql` | `trading_topic`: study topics (name unique per owner ignoring case, area, status, self-assessed level 1–5, logical goal/node link). |
| `V111__tradinglearning_create_journal_entry.sql` | `trading_journal_entry`: dated study/reflection/rule-change entries with optional study minutes and an owner-checked topic FK (`SET NULL` on topic deletion). |
| `V112__tradinglearning_create_paper_trade.sql` | `trading_paper_trade`: paper or real trades as entered (prices, quantity, stop, fees, currency, setup, rationale, lessons); results are derived, never stored. |
| `V113__tradinglearning_create_risk_review.sql` | `trading_risk_review`: periodic reviews (period, rules followed, max risk per trade percent). |

## Phase 9

| Migration | Content |
|---|---|
| `V120__session_create_spring_session.sql` | `spring_session` and `spring_session_attributes`: browser sessions of the web sign-in (Spring Session JDBC 4.2.0 schema, names per PLAN-DATABASE §4, `attribute_bytes JSONB`; framework tables without owner FK; PLAN-DATABASE §6.3h). |
