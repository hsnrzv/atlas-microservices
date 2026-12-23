# Extension 5 — `property` (BE-8.40…BE-8.49)

- Status: **BE-8.40 plan done 2026-12-24**; **BE-8.41…8.49 done** in worktree `feat/phase-8-property` (roadmap is updated on merge).
- Spec: `project-instruction.md` §6.3 (property and investment projects: candidates, purchase price, fees,
  renovation, rent, vacancy, maintenance reserve, financing; assumptions separate from results; gross/net labels and
  the estimate date; no financial advice, no tax or legal calculations), §12.2.
  Shared rules: [README](README.md) §2–§4, especially O-4 and O-6 (read first).
- Package `dev.myatlas.property`, table prefix `property_`, path prefix `/api/v1/property`, OpenAPI tag
  `Property`, Flyway **V90–V92**: planned as V50–V52, renumbered because hobbies merged as V80–V82 after
  freelance and Flyway runs without `outOfOrder` (README §3).
- Allowed dependencies: `shared`, `goals`.

## 1. Bounded context

Property lets the owner compare candidate properties with their own assumptions: price, one-off and running costs,
financing options and expected rent, and get a **transparent, deterministic evaluation** (every formula documented,
every input echoed, missing inputs listed). The goal "buy a rental flat by 2028" with its nodes lives in goals;
the money that should count (down payment, loan, rental income) is entered by the owner as finance impacts on that
goal (O-4, O-6). Evaluations never create or change finance data. No valuation, market data, tax or advice;
every evaluation carries a disclaimer.

## 2. Tables (PLAN-DATABASE §6.3e)

**V90 `property_candidate`** — `title varchar(160) not null`, `location_label varchar(200)`, `listing_url
varchar(2000)` (user supplied, `http`/`https` only, never fetched), `stage varchar(16) not null` (`IDEA`,
`RESEARCHING`, `VIEWED`, `OFFER_MADE`, `PURCHASED`, `RENTED_OUT`, `REJECTED`), `currency varchar(3) not null` (all
amounts of the candidate use it), `purchase_price numeric(19,4)`, `living_area_sqm numeric(9,2)`,
`expected_monthly_rent numeric(19,4)`, `vacancy_percent numeric(5,2)` (0–100), `estimate_date date`, `goal_id`,
`node_id`, `notes varchar(4000)`, `version`. Checks for stage, non-negative amounts, area `> 0`, vacancy range,
URL scheme, node needs goal; `uq_property_candidate_owner_id_id` (FK target → `@NotViolable`).

**V91 `property_cost_item`** — child of a candidate (`owner_id, candidate_id` FK, `on delete cascade`), embedded in
the candidate's `PUT` (replaced as a whole, no own version): `label varchar(120) not null`, `kind varchar(16) not
null` (`ONE_TIME` acquisition cost such as transfer tax, notary, agent, renovation; `MONTHLY` or `YEARLY` running
cost such as non-recoverable service charges, maintenance reserve, insurance, property tax), `amount numeric(19,4)
not null` (`>= 0`), `position smallint`. Max 50 per candidate.

**V92 `property_financing_option`** — child of a candidate, embedded in the `PUT`: `label varchar(120) not null`,
`principal numeric(19,4) not null` (`> 0`), `annual_interest_percent numeric(6,3) not null` (0–30),
`term_months integer not null` (1–600), `repayment varchar(16) not null` (`ANNUITY`, `INTEREST_ONLY`),
`selected boolean not null default false`, `position`. At most one selected per candidate:
`ux_property_financing_option_selected` (partial unique index on `candidate_id where selected`). Max 10 per
candidate.

## 3. API (API-CONTRACT §9.14)

| Method and path | Notes |
|---|---|
| `GET`/`POST /property/candidates` | Paged, sort `updatedAt desc`; filters `stage`, `goalId` |
| `GET`/`PUT`/`DELETE /property/candidates/{propertyCandidateId}` | Body includes `costItems[]` and `financingOptions[]` (full replacement); delete cascades |
| `GET /property/candidates/{propertyCandidateId}/evaluation?financingOptionId=` | Deterministic evaluation; default = the selected option, or none |

`PropertyEvaluation` (all money in the candidate's currency, decimal strings, rounded half-even to 2 places at the
end only): `inputs` (echo), `acquisitionCost` (price + one-time costs), `equity` (acquisition cost − principal),
`monthlyPayment` (annuity: `P·r/(1−(1+r)^−n)` with `r` = annual/12/100, `r = 0` → `P/n`; interest only: `P·r`),
`monthlyOperatingCost` (monthly + yearly/12), `effectiveMonthlyRent` (rent × (1 − vacancy/100)),
`monthlyCashFlowBeforeTax` (effective rent − operating cost − payment), `grossYieldPercent` (rent×12 / price×100),
`netYieldBeforeFinancingPercent` ((effective rent − operating cost)×12 / acquisition cost×100),
`estimateDate` (the candidate's, so the date of the assumptions is always shown), `missingInputs` (field names that
block a value; that value is `null`), `calculationVersion` (`"1"`), `disclaimer`
(fixed text: owner's assumptions, not advice, no tax). Pure `PropertyEvaluator` with `PropertyEvaluatorTest`
covering each formula, zero interest, interest-only, missing inputs and rounding.

Schema names: `PropertyCandidate`, `PropertyCandidateRequest`, `PropertyCandidateStage`, `PropertyCostItem`,
`PropertyFinancingOption`, `PropertyEvaluation`.

Path variables: `{propertyCandidateId}` (the evaluation selects the option with the query parameter
`financingOptionId`; unknown → `404`).

## 4. Rules

- Cost items and financing options are validated with field paths (`costItems[2].amount`); over the limits → `422`.
- More than one `selected` option → `400`.
- Stage changes are free (no workflow); `PURCHASED`/`RENTED_OUT` do not create finance items.
- Goal links as README §2.3; cleanup clears them.

## 5. Items

| ID | Item |
|---|---|
| BE-8.40 | Plan — done |
| BE-8.41 | V90 candidates; CRUD, filters; goal links |
| BE-8.42 | V91/V92 cost items and financing options embedded in the candidate `PUT` |
| BE-8.43 | `PropertyEvaluator` + unit test; `GET …/evaluation` |
| BE-8.44 | `GoalCleanup` listeners |
| BE-8.49 | Exit: `PropertyIT`, `PropertyConstraintsIT`, `PropertySecurityIT`, snapshot, docs |

## 6. Gate 8.5

Candidates with costs and financing options give a transparent evaluation whose formulas are documented and unit
tested, with missing inputs named and a disclaimer; no finance data is created; the property goal and its money
live in goals and finance; deleting the goal clears links. Every new endpoint is in the snapshot with 401, owner
isolation and precondition tests; constraint, modularity and layering tests are green.
