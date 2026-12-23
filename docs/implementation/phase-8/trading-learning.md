# Extension 7 — `tradinglearning` (BE-8.60…BE-8.69)

- Status: **BE-8.60 plan done 2026-12-24; BE-8.61…BE-8.69 implemented** in worktree `feat/phase-8-trading-learning`.
- Spec: `project-instruction.md` §6.7 (trading education and journal: learning milestones per area, paper trading,
  optional journal, user-entered performance; **no buy/sell signals, automated trading, leverage recommendations,
  expected returns or market data**; a visible statement that results do not predict future performance), §12.2, §13.
  Shared rules: [README](README.md) §2–§4 (read first).
- Package `dev.myatlas.tradinglearning`, table prefix `trading_`, path prefix `/api/v1/trading`, OpenAPI tag
  `Trading learning`, Flyway **V110–V113**: planned as V70–V73, renumbered because relationship merged as V100–V101
  before it and Flyway runs without `outOfOrder` (README §3).
- Allowed dependencies: `shared`, `goals`.

## 1. Bounded context

A learning workspace for trading: topics the owner studies (with one self-assessed level, O-7), a journal (study
notes, reflections, rule changes) with study minutes (O-2), a log of paper trades — or real trades written down
for review — with a deterministic result and R-multiple, and periodic risk reviews against the owner's own rules.
Courses and books are career learning items on the same goal (O-9); money that should count (course fees,
trading capital) is finance impacts (O-4); trade results are information only and never reach finance.
Instruments are free text; nothing is fetched, priced or recommended. Every summary carries a disclaimer.

## 2. Tables (PLAN-DATABASE §6.3g)

**V110 `trading_topic`** — `name varchar(120) not null` (`ux_trading_topic_owner_name`, `lower(name)`),
`area varchar(24) not null` (`TECHNICAL_ANALYSIS`, `FUNDAMENTAL_ANALYSIS`, `MACRO`, `RISK_MANAGEMENT`,
`PSYCHOLOGY`, `ROUTINE_AND_REVIEW`, `OTHER`), `status varchar(16) not null` (`TO_LEARN`, `LEARNING`, `PRACTISING`,
`DONE`), `self_assessed_level smallint` (1–5), `goal_id`, `node_id`, `notes varchar(4000)`, `version`;
`uq_trading_topic_owner_id_id` (FK target → `@NotViolable`).

**V111 `trading_journal_entry`** — `occurred_on date not null`, `kind varchar(16) not null` (`STUDY`, `REFLECTION`,
`RULE_CHANGE`, `OTHER`), `title varchar(160) not null`, `body varchar(8000)`, `study_minutes integer` (1–1440),
`topic_id uuid` (FK `fk_trading_journal_entry_topic` (`owner_id, topic_id`) → `trading_topic (owner_id, id)`
`on delete set null (topic_id)`, PostgreSQL 15+ column list, so deleting a topic keeps the entry; the entry's
version is not increased by the database, which is acceptable because the topic reference is informational),
`version`.

**V112 `trading_paper_trade`** — `mode varchar(8) not null` (`PAPER`, `REAL`; `REAL` is a journal record only),
`instrument varchar(60) not null` (free text), `direction varchar(8) not null` (`LONG`, `SHORT`),
`opened_on date not null`, `closed_on date` (≥ opened), `entry_price numeric(19,6) not null` (`> 0`),
`exit_price numeric(19,6)` (required iff closed), `quantity numeric(19,6) not null` (`> 0`),
`stop_price numeric(19,6)`, `fees numeric(19,4)` (`>= 0`), `currency varchar(3) not null`, `setup varchar(160)`,
`rationale varchar(4000)`, `lessons varchar(4000)`, `topic_id` (FK `fk_trading_paper_trade_topic`, as above),
`version`; index
(`owner_id, opened_on desc`).

**V113 `trading_risk_review`** — `reviewed_on date not null`, `period_from date not null`, `period_to date not
null` (≥ from), `rules_followed boolean not null`, `max_risk_per_trade_percent numeric(5,2)` (0–100, the owner's
rule), `notes varchar(4000)`, `version`.

## 3. API (API-CONTRACT §9.16)

| Method and path | Notes |
|---|---|
| `GET`/`POST /trading/topics`, `GET`/`PUT`/`DELETE /trading/topics/{tradingTopicId}` | Sort `area, name`; filters `status`, `area`, `goalId` |
| `GET`/`POST /trading/journal`, `GET`/`PUT`/`DELETE /trading/journal/{journalEntryId}` | Sort `occurredOn desc`; filters `from`, `to`, `kind`, `tradingTopicId` |
| `GET`/`POST /trading/trades`, `GET`/`PUT`/`DELETE /trading/trades/{paperTradeId}` | Sort `openedOn desc`; filters `mode`, `open` (bool), `from`, `to` |
| `GET /trading/trades/summary?mode=&from=&to=` | Deterministic summary, below |
| `GET`/`POST /trading/risk-reviews`, `GET`/`PUT`/`DELETE /trading/risk-reviews/{riskReviewId}` | Sort `reviewedOn desc` |

Derived on `TradingPaperTrade` (pure `TradeResultCalculator` + unit test): `result` = (exit − entry) × qty × (+1
long / −1 short) − fees, `null` while open; `resultPercent` on entry value; `initialRisk` = |entry − stop| × qty
(null without stop); `rMultiple` = result / initialRisk.

`TradingTradeSummary` per currency (never converted): `closedTrades`, `wins`, `losses`, `winRatePercent`,
`totalResult`, `averageResult`, `averageRMultiple` (over trades with a stop), `openTrades`, plus `disclaimer`
(learning record, not advice; results are not part of finance). `mode` defaults to `PAPER`.

Derived on `TradingTopic`: `studyMinutes` (sum of linked journal entries).

Schema names: `TradingTopic`, `TradingTopicRequest`, `TradingTopicArea`, `TradingJournalEntry`,
`TradingJournalEntryRequest`, `TradingPaperTrade`, `TradingPaperTradeRequest`, `TradingTradeSummary`,
`TradingRiskReview`, `TradingRiskReviewRequest`.

Path variables: `{tradingTopicId}`, `{journalEntryId}`, `{paperTradeId}`, `{riskReviewId}`.

## 4. Rules

- Dates not in the future; `closedOn` and `exitPrice` both or neither (`400`).
- A `stopPrice` on the wrong side of the entry (long: stop ≥ entry; short: stop ≤ entry) → `400`.
- Topic names unique per owner (`422`); unknown `tradingTopicId` in a body → `404`.
- Goal links (topics only) as README §2.3; cleanup clears them.
- No fields for broker accounts, credentials, tickers lookups or market prices.

## 5. Items

| ID | Item |
|---|---|
| BE-8.60 | Plan — done |
| BE-8.61 | V110 topics; CRUD; goal links |
| BE-8.62 | V111 journal; CRUD; topic reference and topic delete behaviour |
| BE-8.63 | V112 paper trades; CRUD; `TradeResultCalculator` + unit test |
| BE-8.64 | `GET /trading/trades/summary` |
| BE-8.65 | V113 risk reviews; CRUD |
| BE-8.66 | `GoalCleanup` listeners |
| BE-8.69 | Exit: `TradingLearningIT`, `TradingLearningConstraintsIT`, `TradingLearningSecurityIT`, snapshot, docs |

## 6. Gate 8.7

Trading learning is a goal with nodes; topics, journal, paper trades and risk reviews are recorded; trade results
and the summary are deterministic, per currency, with a disclaimer, and never reach finance; no market data,
signals or advice exist; deleting the goal clears links. Every new endpoint is in the snapshot with 401, owner
isolation and precondition tests; constraint, modularity and layering tests are green.
