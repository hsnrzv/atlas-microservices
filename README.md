# atlas-backend (repository `atlas-microservices`)

Backend for **IKIGAI ATLAS**, a private personal planning system that turns long-term life goals into a
visual roadmap. This repository owns the Spring Boot application, its domain modules, the REST API
contract, the Flyway database migrations, the backend tests and the backend container image.

> **About the repository name.** The repository is called `atlas-microservices` for historical reasons.
> The backend is a **modular monolith**: one deployable Spring Boot application whose business
> capabilities are separate modules with enforced boundaries (Spring Modulith). There are no
> microservices, message brokers or per-module databases. See
> [ADR-0002](docs/adr/0002-modular-monolith-with-spring-modulith.md).

**Status:** Phases 1–8 are closed, and Phase 9 part 1 (public sign-up and web sign-in through the backend, BFF) is
running on the test stage. The modules serve the `/api/v1` endpoints of
[API-CONTRACT §9](docs/architecture/API-CONTRACT.md); the committed OpenAPI snapshot is
[docs/api/openapi.json](docs/api/openapi.json). The web signs in with a session cookie
([Sign-in (BFF)](#sign-in-bff)), and every other client sends a bearer token. Next steps are in
[docs/implementation/roadmap.md](docs/implementation/roadmap.md).

## Prerequisites

| Tool | Version | Notes |
|---|---|---|
| JDK | 25 (LTS) | `JAVA_HOME` must point to a JDK 25 ([ADR-0008](docs/adr/0008-java-25-lts-runtime.md)). `./mvnw` uses `JAVA_HOME` before the `java` on the `PATH`. The build fails fast (Maven Enforcer) on Java < 25. |
| Docker | Docker Desktop or Docker Engine with Compose v2 | Needed for the local database (`compose.yaml`) and for the Testcontainers integration tests. |
| Maven | none | Use the Maven Wrapper (`./mvnw`, Maven 3.10.1). |

```bash
# macOS example; adjust the path to your JDK 25
export JAVA_HOME=$(/usr/libexec/java_home -v 25)
./mvnw -v
```

## Quick start

```bash
git clone git@github.com:hsnrzv/atlas-microservices.git
cd atlas-microservices
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
curl -s http://localhost:8080/actuator/health   # {"groups":["liveness","readiness"],"status":"UP"}
curl -s http://localhost:8080/api/v1/dashboard  # the local development identity needs no token
```

The `local` profile starts [`compose.yaml`](compose.yaml) (PostgreSQL 18, **local-only** credentials
`atlas`/`atlas`, database `atlas`) through Spring Boot's Docker Compose support, connects to it, and runs
the Flyway migrations into schema `atlas`. Stopping the application stops the container; the data
volume is kept. Remove it with `docker compose down -v`.

In `local`, requests **without** an `Authorization` header act as the fixed development user
(`atlas.security.dev-identity`, issuer `urn:atlas:local`, subject `local-user`; ADR-0005 §6). The application
refuses to start when this identity is enabled with any other profile. The OpenAPI document is served at
`/v3/api-docs` in `local` only.

Demo data exists **only on the local stage**: the `local` profile turns `atlas.demo-data.enabled` on, so the
first request creates `local-user` together with one sample goal. The sample goal is created when an owner is
registered, so an existing `local-user` keeps its data; reset the database (`docker compose down -v`) or use a
fresh subject (`ATLAS_SECURITY_DEV_IDENTITY_SUBJECT=demo-user`) to get it again. Start with
`ATLAS_DEMO_DATA_ENABLED=false` for an empty account.

If port 5432 is already used on your machine (for example by a natively installed PostgreSQL), pick
another host port:

```bash
ATLAS_DB_PORT=15432 ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

The full local stack (frontend + backend + edge proxy on port 8000) is started from
[`atlas-infra/local`](https://github.com/hsnrzv/atlas-infra).

### Local integration with the frontend

To develop the [`atlas`](https://github.com/hsnrzv/atlas) frontend against this backend without containers
(BE-4.2):

```bash
# terminal 1: backend on :8080 with the compose database and the development identity
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
# the first request creates local-user with the sample goal (demo data, local stage only)

# terminal 2: frontend on :4200; the dev server proxies /api to :8080
cd ../atlas
npm start
```

- The Angular dev server proxies `/api` to `http://localhost:8080` (`proxy.conf.json`). The browser sees a single
  origin, so the backend needs no CORS configuration, and there is none.
- The frontend's `auth` flag is off, so it sends no `Authorization` header. The `local` profile authenticates such
  requests as the development user (`urn:atlas:local` / `local-user`). A request **with** an `Authorization` header is
  not replaced by the development user; without a configured issuer it is rejected with `401`.
- Each development subject is its own owner. Change `ATLAS_SECURITY_DEV_IDENTITY_SUBJECT` for a clean workspace,
  or reset all data with `docker compose down -v`.
- A request may name another development subject in the `X-Atlas-Dev-User` header (`[A-Za-z0-9._:-]{1,64}`,
  otherwise `400`). The frontend's Playwright suite sends a unique value per test, so every test gets a fresh owner
  with its own sample goal and tests never share state. The header is read only while the development identity is
  enabled, which is never on a deployed stage.
- The OpenAPI document at `http://localhost:8080/v3/api-docs` matches the committed
  [`docs/api/openapi.json`](docs/api/openapi.json) that the frontend generates its types from.
- Checked on 2026-11-30: the frontend's welcome and onboarding state, My Atlas dashboard and recent progress load
  from the backend through the proxy.

## Commands

| Task | Command |
|---|---|
| Full build: compile, unit + modularity tests, Testcontainers integration tests, enforcer, package | `./mvnw verify` |
| Unit and modularity tests only (no Docker) | `./mvnw test` |
| Run locally with the compose database | `./mvnw spring-boot:run -Dspring-boot.run.profiles=local` |
| Build the jar (skip tests) | `./mvnw -DskipTests package` → `target/atlas-backend.jar` |
| Build the container image | `docker build -t atlas-backend:local .` |
| Run the image against an existing database | see [Container image](#container-image) |
| Stop and delete the local database | `docker compose down -v` |
| Spring Modulith module documentation | generated by `./mvnw test` into `target/spring-modulith-docs/` |
| Coverage report and gate (unit + integration: ≥ 80 % lines overall, ≥ 90 % lines and branches in `goals.domain`; PLAN-BACKEND §8) | `./mvnw verify` → `target/site/jacoco/` |
| Refresh the OpenAPI snapshot after an intended API change | `./mvnw verify -Dopenapi.update=true`, then review the diff of `docs/api/openapi.json` |
| Check the snapshot for breaking API changes (needs [oasdiff](https://github.com/oasdiff/oasdiff)) | `.github/scripts/openapi-diff.sh origin/main` (CI: `openapi-publish`, [API-CONTRACT §11.2](docs/architecture/API-CONTRACT.md#112-publishing-and-breaking-change-check-phase-4-be-41)) |
| Latency check: p95 of `GET /dashboard` and `GET /goals/{id}/tree` with a 500-node goal (BE-4.6; needs `curl`, `jq`) | `scripts/perf-check.sh` against a running backend; see [Test-stage readiness](#test-stage-readiness-phase-4) |
| CycloneDX SBOM of the application dependencies | generated by `./mvnw package` into `target/classes/META-INF/sbom/application.cdx.json` (also in the jar) |

Integration tests (`*IT`) are skipped, not failed, when Docker is unavailable. CI requires them to run.

## Configuration

There are three stages: **local** (developer machine), **test** and **prod** (separate Azure
environments in `atlas-infra`, ADR-0011: each has its own PostgreSQL Flexible Server, Key Vault and k3s cluster). All configuration of the deployed stages comes from **environment variables**; there
are no `application-test/prod.yaml` files because they differ only in values, not in structure. Secrets are
never stored in this repository.

| Variable | Example | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `test`, `prod` | Stage name (`local` only on a developer machine or in the `atlas-infra/local` stack). Profiles other than `local` log JSON (ECS). |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://db-host:5432/atlas` | JDBC URL of database `atlas`. |
| `SPRING_DATASOURCE_USERNAME` | `atlas` | Database user (owner of schema `atlas`, or a user with `CREATE` on the database for the first migration). |
| `SPRING_DATASOURCE_PASSWORD` | from a secret store | Database password. |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` | `https://login.example/tenant/v2.0` | JWT issuer (OIDC discovery and JWKS; ADR-0005). Required outside `local`: without it (and without the local identity) start-up fails with a message naming this variable. |
| `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_AUDIENCES` | `api://atlas` | Accepted JWT audience(s), comma-separated. Required whenever an issuer is set: start-up fails without it, because an issuer alone would accept every token of the tenant. |
| `ATLAS_SECURITY_SUBJECT_CLAIM` | `oid` on test and prod, `sub` by default | Claim that identifies the owner together with `iss`, for tokens and for sessions. Entra's `sub` differs per application, `oid` does not, so web and native sign-ins map to one owner (BFF-1). A token or ID token without this claim gets `401`. |
| `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID` | client ID of `atlas-web-test` | Web sign-in (BFF): the backend's confidential OIDC client. Without it there is no web sign-in (`/api/auth/login` answers `404`); `prod` refuses to start without it. See [Sign-in (BFF)](#sign-in-bff). |
| `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_SECRET` | from Key Vault `atlas-web-client-secret` | Client secret of that client (180 days; rotation in `atlas-infra`). |
| `SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI` | same value as `…_RESOURCESERVER_JWT_ISSUER_URI` | Issuer of the web sign-in. Required with a client ID, and must equal the resource-server issuer, so both channels produce the same `iss`; start-up fails otherwise. |
| `SPRING_SESSION_TIMEOUT` | `30m` (default) | Idle timeout of a browser session. Optional. |
| `ATLAS_SECURITY_SESSION_ABSOLUTE_TIMEOUT` | `12h` (default) | A browser session ends after this, however active (BFF-3). Optional. |
| `ATLAS_SECURITY_SESSION_PRE_LOGIN_TIMEOUT` | `10m` (default) | Idle timeout of a session that only holds a started sign-in (BFF-9). Optional. |
| `ATLAS_IDEMPOTENCY_PURGE_CRON` | `0 17 * * * *` (default) | Spring cron of the hourly purge of expired `Idempotency-Key` records (24 h lifetime). Optional. |
| `ATLAS_DEMO_DATA_ENABLED` | `true` in `local`, `false` elsewhere | Demo mode ([B-11](docs/plan/PLAN-BACKEND.md)), **local stage only**: every owner registered while it is `true` gets exactly one sample goal (a Master's degree plan), created through the normal use cases. Owners that already exist are not changed. Start-up fails if it is `true` without the `local` profile or together with `test`/`prod`. Optional (`false` gives an empty local account). |
| `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError` | JVM options (image default shown). |

| Profile | Where | Database | Logs |
|---|---|---|---|
| `local` | developer machine (`spring-boot:run`, or the container in `atlas-infra/local`) | `compose.yaml` via `spring-boot-docker-compose`, or `SPRING_DATASOURCE_*` in the container | human-readable; demo data and local identity on |
| `test`, `prod` | Kubernetes on Azure (`atlas-infra`) | `SPRING_DATASOURCE_*` env vars | JSON (Elastic Common Schema) |
| tests | `./mvnw verify` | Testcontainers `postgres:18.6-alpine` | JSON |

Key runtime facts:

- HTTP port `8080`; API base path `/api/v1`. Every endpoint needs a signed-in owner (a bearer JWT or the web
  session) and is owner-scoped (another owner's resource answers `404`).
- Sign-in and sign-out of the web live under `/api/auth/**` ([Sign-in (BFF)](#sign-in-bff)).
- Health: `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness`; build info at
  `/actuator/info`. No other actuator endpoints are exposed.
- Errors use RFC 9457 Problem Details (`application/problem+json`).
- Graceful shutdown with a 20 s timeout per phase (fits a 30 s Kubernetes termination grace period).
- Hibernate never changes the schema (`ddl-auto=validate`); Flyway owns schema `atlas`
  (see [migration rules](src/main/resources/db/migration/README.md)).

### Sign-in (BFF)

The web signs in **through the backend** (ADR-0005 §3, Phase 9 plan
[bff-session.md](docs/implementation/phase-9/bff-session.md)). The backend is a confidential OIDC client of
Microsoft Entra External ID (Authorization Code with PKCE S256). Sign-up, sign-in and password reset are Entra's
hosted, Atlas-branded pages; Atlas never sees a password. The browser holds only two cookies and never a token.

| Endpoint | Answer |
|---|---|
| `GET /api/auth/login[?returnTo=/path]` | `302` to Entra's sign-in page (through `/api/auth/oauth2/authorization/oidc`), or straight to `returnTo` when already signed in (in `local`, always). `404` when neither a client nor the development identity is configured |
| `GET /api/auth/signup[?returnTo=/path]` | The same, with `prompt=create`: Entra opens the sign-up form (email code, password, display name) |
| `GET /api/auth/login/oauth2/code/oidc` | The callback, called only by Entra: `302 <returnTo>` (default `/`), or `302 /sign-in?authError=access_denied\|sign_in_failed`, never `401` |
| `GET /api/v1/me` | `200 {"displayName": …}`; the first call creates the owner |
| `POST /api/auth/logout` | Needs `X-XSRF-TOKEN`. Ends the session and answers `200 {"logoutUrl": …}`; the SPA navigates there to end the Entra session, which returns to `/`. `logoutUrl` is `null` without an Entra session |

`returnTo` must be a relative SPA path (one leading `/`, not `/api/…`, at most 512 characters); anything else
becomes `/`.

How a request is authenticated:

- A request to `/api/**` (except `/api/auth/**`) **with** an `Authorization` header goes to the stateless bearer
  chain (JWT, no CSRF, a session cookie is ignored). Scripts, the test token and the native apps (Phase 10) use it.
- Every other request goes to the browser chain: the session cookie `__Host-atlas-session` (`HttpOnly; Secure;
  SameSite=Lax; Path=/`) or, in `local`, the development identity. Sessions are rows in `spring_session*` (V120,
  Spring Session JDBC, attributes as `jsonb`), so they survive restarts and are shared by all replicas. A row holds
  the ID token for logout, never an access or refresh token. A row that cannot be read means "signed out" (`401`),
  never `500`.
- Writes (`POST`, `PUT`, `PATCH`, `DELETE`) on the browser chain need the `X-XSRF-TOKEN` header with the value of
  the `XSRF-TOKEN` cookie, which the first browser response sets. A missing or wrong header gives
  `403 CSRF_REJECTED`, or `401` when nobody is signed in. A `_csrf` form parameter is never accepted.
- Sessions end after 30 minutes idle or 12 hours in total; a started sign-in expires after 10 minutes.
- The owner is `iss` plus the claim `ATLAS_SECURITY_SUBJECT_CLAIM` (`oid` on Entra), the same for a session and a
  token of the same person.

Start-up fails when: `prod` has no client; a registration other than `oidc` is configured; the client issuer is
missing or differs from the resource-server issuer; the development identity is enabled together with a client;
or the `__Host-` cookie is not `Secure` with `Path=/` and no domain. `test` starts without the client, with web
sign-in off.

Security events are logged without tokens, codes, names or email addresses: `auth.sign-in.succeeded` (with the
owner ID), `auth.sign-in.failed` (with the `authError` code and an Entra `AADSTS…` code, for example `AADSTS7000222`
for an expired client secret), `auth.signed-out` and `auth.session.expired`.

**Locally** nothing changes: `local` has no client, so the development identity signs every request in, and
`/api/auth/login` redirects to `returnTo`. The frontend (`npm start`) sends `X-XSRF-TOKEN` on writes, and the
Playwright suite's `X-Atlas-Dev-User` header is exempt from CSRF. A local identity provider would need HTTPS for
the `__Host-` cookie; none is set up.

**Infra hand-off** (`atlas-infra`, done for test in `environments/test`, 2026-12-27): the three
`SPRING_SECURITY_OAUTH2_CLIENT_*` values (the secret through the ExternalSecret `atlas-backend-oidc` from the Key
Vault secret `atlas-web-client-secret`),
`ATLAS_SECURITY_SUBJECT_CLAIM=oid`, the Entra user flow with sign-up enabled and the display name collected,
Atlas branding, the redirect URI `https://<host>/api/auth/login/oauth2/code/oidc`, the post-logout URI
`https://<host>/`, the optional ID-token claim `login_hint` (sent back as `logout_hint`, so Entra signs out without
asking "Pick an account"), and an Ingress rate limit on `/api/auth/**` (Traefik, 20 requests per minute per client
address). Traefik ends TLS, and
`server.forward-headers-strategy: native` turns its `X-Forwarded-Proto` into an `https` redirect URI. Prod repeats
this in its own tenant before the first prod release.

Quick check against a stage:

```bash
curl -s -o /dev/null -w '%{http_code} %{redirect_url}\n' https://test.myatlas.dev/api/auth/login
# 302 https://test.myatlas.dev/api/auth/oauth2/authorization/oidc
curl -s -o /dev/null -w '%{http_code}\n' https://test.myatlas.dev/api/v1/me   # 401 without a session
```

### Test-stage readiness (Phase 4)

The backend side of BE-4.5/BE-4.6 is in place and the test stage `https://test.myatlas.dev` is live and open to
the Internet since Phase 9 (no IP limit on any stage). People sign in through `/sign-in`
([Sign-in (BFF)](#sign-in-bff)). The `atlas` test-stage e2e suite runs in GitHub Actions and signs in there as the
e2e user. Scripts still authenticate with the test-only client `atlas-e2e-test`
([R-2](docs/plan/PLAN-BACKEND.md), decided 2026-12-03): `ATLAS_TOKEN="$(../atlas-infra/scripts/test-token.sh)"`
prints an access token (client credentials; the client ID and secret stay on your machine). The owner is the
token's `oid`, the client's service principal, so every run acts as the same owner: create and delete your own
data.

- `atlas-test` needs `SPRING_PROFILES_ACTIVE=test`, `SPRING_DATASOURCE_*` from the secret
  `atlas-backend-db`, and both `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` and `_AUDIENCES` (set in
  `atlas-infra/environments/test` since 2026-12-03; without them the pod stops at start-up with
  `No JWT provider is configured`). The web sign-in adds the values in [Sign-in (BFF)](#sign-in-bff).
- The local identity (`atlas.security.dev-identity.enabled`) and demo data (`ATLAS_DEMO_DATA_ENABLED`) refuse
  to start with `test` or `prod` (and the retired names `dev`, `staging`); test-stage requests always need a
  token from the configured issuer or a session signed in there, and the test database contains only data created
  through the API.
- If the issuer's discovery document cannot be loaded, the application still starts and becomes ready
  (the decoder is resolved on the first token). Requests with a token then get
  `500 INTERNAL_ERROR` Problem Details with a logged `traceId`, and requests without one get `401`. The web
  sign-in client is different: it loads the discovery document at start-up, so with the client configured the pod
  does not start (Kubernetes retries it) while Entra is unreachable.
- Latency (BE-4.6): `ATLAS_BASE_URL=https://<test host> ATLAS_TOKEN=<access token> scripts/perf-check.sh`
  creates a 500-node goal for the token's owner, measures 200 requests per endpoint (optionally
  `ATLAS_PERF_CONCURRENCY`) against the proposed target p95 < 300 ms, and deletes the goal again. Local
  reference on a developer laptop (Apple silicon, local profile, compose PostgreSQL, 2026-11-30), **not a
  test-stage result**: `GET /dashboard` p95 30 ms, `GET /goals/{id}/tree` p95 20 ms (1 client; 8 clients:
  31 ms and 16 ms). The test-stage run (2026-12-23, `atlas-e2e-test` client) passed the 300 ms target.

## Container image

Multi-stage [`Dockerfile`](Dockerfile): build on `eclipse-temurin:25-jdk-noble`, run on
`eclipse-temurin:25-jre-noble` as non-root UID/GID `10001`, with Spring Boot layered extraction.

```bash
docker build -t atlas-backend:local \
  --build-arg VERSION=0.0.1-SNAPSHOT \
  --build-arg REVISION=$(git rev-parse HEAD) \
  --build-arg CREATED=$(date -u +%Y-%m-%dT%H:%M:%SZ) .

docker run --rm -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=local \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/atlas \
  -e SPRING_DATASOURCE_USERNAME=atlas \
  -e SPRING_DATASOURCE_PASSWORD=atlas \
  atlas-backend:local
```

The image does not contain Spring Boot's Docker Compose support, so the `local` profile in a container uses the
`SPRING_DATASOURCE_*` variables; it still enables the development identity and the demo data. Deployed stages use
`test` or `prod` with an issuer and audience, and for the web sign-in the client values (see
[Configuration](#configuration)).

Build arguments `VERSION`, `REVISION` and `CREATED` only fill OCI labels. The application writes only to
`/tmp`; with a read-only root filesystem mount an `emptyDir` at `/tmp`. CI scans every image with Trivy
(fixable critical/high fail, exceptions in [`.trivyignore`](.trivyignore)) and uploads an image SBOM. Third-party
licence texts are in the image under `/licenses` ([`licenses/README.md`](licenses/README.md)).

Every push to `main` publishes the immutable tag `ghcr.io/hsnrzv/atlas-backend:main-<12-char sha>` with provenance and
SBOM attestations (an existing tag is never overwritten, `latest` is never pushed), scans the published digest and
opens or updates the PR `chore/bump-backend-test` in `atlas-infra` that pins `environments/test` to the new tag and
digest (BE-2.4, `atlas-infra` ADR-0007). The bump PR needs a GitHub App installed on `atlas-infra` with
`contents: write` and `pull-requests: write`, configured here as the repository variable `ATLAS_INFRA_APP_CLIENT_ID`
and the secret `ATLAS_INFRA_APP_PRIVATE_KEY`; without them the job is skipped with a warning.

### Releasing to prod

Publish a GitHub release from `main` with the tag `X.Y.Z` (or `vX.Y.Z`), after the e2e suite passed on test:

```bash
gh release create 1.0.0 --target main --generate-notes
```

The `release` workflow ([`release.yml`](.github/workflows/release.yml)) checks that test runs the image of the release
commit (or of an ancestor followed only by documentation changes), tags that digest `X.Y.Z` in GHCR without rebuilding,
and asks `atlas-infra` to open the prod promotion PR (`repository_dispatch` `promote-prod`, the same GitHub App). It
fails without tagging while test still runs an older image; re-run it once test runs the release commit. Prod changes
only after that PR is approved and merged and `atlas-prod` is synced by hand (`atlas-infra`
`docs/runbooks/promotion.md`). Pre-releases are ignored.

## Project structure

```text
.
├── .github/
│   ├── workflows/backend-ci.yml         # ./mvnw verify (+ Testcontainers), coverage report, SBOM, dependency review on PRs
│   ├── workflows/backend-container.yml  # docker build + smoke test + Trivy scan and image SBOM; on main: GHCR publish + atlas-infra test bump PR
│   ├── workflows/openapi-publish.yml    # PRs: OpenAPI breaking-change check (oasdiff); main: versioned OpenAPI artifact
│   ├── workflows/release.yml            # published release X.Y.Z: tag test's digest X.Y.Z, request the prod promotion PR
│   ├── scripts/detect-code-changes.sh   # both build workflows skip the build for documentation-only changes (docs/**, *.md)
│   ├── scripts/openapi-diff.sh, install-oasdiff.sh  # used by openapi-publish (the diff script also runs locally)
│   ├── scripts/resolve-release-image.sh # used by release: the image test runs must be the release commit's
│   ├── CODEOWNERS, dependabot.yml, pull_request_template.md
├── .mvn/wrapper/                        # Maven Wrapper configuration (Maven 3.10.1)
├── docs/
│   ├── adr/                             # Architecture Decision Records (this repository)
│   ├── api/openapi.json                 # committed OpenAPI snapshot (checked by OpenApiSnapshotIT)
│   ├── architecture/                    # DOMAIN-MODULES.md, API-CONTRACT.md
│   ├── implementation/                  # roadmap.md, phase reviews
│   └── plan/                            # PLAN-BACKEND.md, PLAN-DATABASE.md
├── licenses/                            # SPDX licence texts copied into the image (/licenses/texts)
├── scripts/perf-check.sh                # BE-4.6 latency check against a running backend (local or test)
├── src/main/java/dev/myatlas/           # AtlasApplication + modules shared, profile, onboarding, ikigai, goals, dashboard
├── src/main/resources/
│   ├── application.yaml                 # common configuration
│   ├── application-local.yaml           # developer machine profile
│   └── db/migration/                    # Flyway migrations + rules (README.md)
├── src/test/java/dev/myatlas/           # unit tests, *IT per module, *ConstraintsIT, SecurityIT, MigrationIT, OpenApiSnapshotIT, ModularityTests, LayeringTests
├── compose.yaml                         # LOCAL ONLY PostgreSQL 18 for the 'local' profile
├── Dockerfile, .dockerignore
└── pom.xml, mvnw, mvnw.cmd
```

## Documentation

- [Backend plan](docs/plan/PLAN-BACKEND.md) and [database plan](docs/plan/PLAN-DATABASE.md)
- [Implementation roadmap](docs/implementation/roadmap.md) (phase order and gates)
- [Domain modules and allowed dependencies](docs/architecture/DOMAIN-MODULES.md)
- [API contract](docs/architecture/API-CONTRACT.md) and the [OpenAPI snapshot](docs/api/openapi.json)
- [Architecture Decision Records](docs/adr/README.md)
- [Third-party notices](THIRD-PARTY-NOTICES.md), [contributing](CONTRIBUTING.md), [security policy](SECURITY.md)

Related repositories:

- [`hsnrzv/atlas`](https://github.com/hsnrzv/atlas): Angular + Capacitor client, design system, and the
  cross-repository documents (system context, implementation roadmap, dependency/license matrix,
  cross-cutting ADRs).
- [`hsnrzv/atlas-infra`](https://github.com/hsnrzv/atlas-infra): local full-stack compose, Kubernetes
  (Kustomize) and Argo CD GitOps configuration, runbooks, infrastructure/CI-CD plan.

## License

No license has been chosen yet (open owner decision). Until then, all rights are reserved by the
repository owner.
