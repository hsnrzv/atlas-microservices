# Phase 9, part 1 — web sign-in through the backend (BFF) (BE-9.00…BE-9.09)

- Status: **Planned 2026-12-23**, awaiting owner approval of the decisions in §4. No code yet.
- Scope: BFF login under `/api/auth/**`, `GET /api/v1/me`, logout, the CSRF cookie and the Spring Session JDBC
  store. This answers FQ-22 (`phase-2-contract-review.md` §2) and implements ADR-0005 §3. Every other Phase 9 item
  (account export/deletion, migrate-only mode, tracing/metrics, threat model, prod promotion) is planned separately
  (§10).
- Spec: `project-instruction.md` §13.1 (OIDC, BFF for the web, HttpOnly secure cookies with CSRF, no test identity in
  production), §13.2 (no tokens or personal data in logs), §17.2 (security tests). Decisions: ADR-0005, PLAN-BACKEND
  B-1, B-2 and B-8.
- Inputs checked on 2026-12-23:
  - Boot 4.2.0 manages Spring Security 7.2.0, Spring Session 4.2.0 and Jackson 3.1.8. The starter is
    `spring-boot-starter-session-jdbc`.
  - `atlas`: `AtlasSession` and `atlasAuthInterceptor` (F4-5) sit behind the `auth` flag. They use
    `withXsrfConfiguration` (`XSRF-TOKEN` cookie, `X-XSRF-TOKEN` header), and the CSP sets `connect-src 'self'` and
    `form-action 'self'`.
  - `atlas-infra`: the azure-environments runbook §2.1 (INF-9.1, test) defines the app registration
    `atlas-web-test`, the callback `/api/auth/login/oauth2/code/oidc`, the post-logout URI `https://test.myatlas.dev/`
    and the Key Vault secret `atlas-web-client-secret`.
- Flyway: **V120–V129** are reserved for Phase 9; this part uses V120.
- Package `dev.myatlas.shared.security` (filter chains, sign-in and sign-out handlers, guards); `/me` lives in
  `dev.myatlas.profile.api`, because `profile` owns the owner mapping. No new module.

## 1. Where we start

| Piece | Today (Phases 3–4) |
|---|---|
| `/api/**` | One stateless resource-server chain: JWT validated for issuer, audience, expiry and signature; CSRF off; no session |
| Owner | `JustInTimeCurrentOwner` maps `(iss, sub)` of the JWT to `profile_app_user` and creates the owner on the first request |
| `local` | `DevIdentityFilter` turns requests without `Authorization` into a fixed or `X-Atlas-Dev-User` subject; guards keep it out of `test`/`prod` |
| test stage | Bearer tokens only (`atlas-e2e-test`, R-2); the frontend runs with `auth: false` |
| Frontend | F4-5 is ready: bootstraps `GET /api/v1/me`, turns a `401` into a full-page `GET /api/auth/login`, and sends `X-XSRF-TOKEN` on same-origin writes |

## 2. Target design

### 2.1 Two filter chains, chosen per request

| Order | Chain | Matches | Authentication | Session | CSRF |
|---|---|---|---|---|---|
| 1 | `bearerApi` | `/api/**` with an `Authorization` header, except `/api/auth/**` | JWT resource server (unchanged) | none (stateless) | off: a header cannot be forged across sites |
| 2 | `browser` | everything else | OIDC login (BFF session); in `local`, also the development identity | Spring Session JDBC, created only by sign-in | on for `/api/**`, except requests that carry `X-Atlas-Dev-User` while the development identity is enabled |

- Public paths stay as they are: `/actuator/health/**`, `/actuator/info`, `/v3/api-docs/**` and `/error`.
  `/api/auth/login`, the authorization endpoint and the callback are also public.
- A `401` is always Problem Details (`UNAUTHENTICATED`), never a redirect to the login page. The SPA decides when to
  navigate (F4-5).
- A request with both a bearer token and a session cookie uses the token and ignores the cookie.
- Bearer clients are unaffected: the test-stage e2e suite, and the native client from Phase 10.

### 2.2 Owner key: the configured subject claim (`oid` for Entra)

Entra issues a **pairwise `sub` per application**: the ID token of `atlas-web-test` and the access tokens for
`atlas-api-test` carry different `sub` values for the same person. `oid` is the same in every application of the
tenant (Microsoft identity platform, ID and access token claims references; the infra runbook §2.1 hand-off). If the
key stayed `sub`, web and native sign-ins would create two owners.

- New property `atlas.security.subject-claim` (`ATLAS_SECURITY_SUBJECT_CLAIM`), default `sub`, set to `oid` on test
  and prod. `AuthenticatedSubject` reads `iss` plus this claim from a JWT (bearer or development identity) and from
  the OIDC user of a session. If the claim is missing, the request gets `401`. The development identity writes its
  subject into the configured claim as well.
- `profile_app_user.subject` keeps its column; its meaning becomes "value of the subject claim". No migration is
  needed: prod has no data yet, and on test only the e2e owner exists. For app-only tokens Entra sets `oid` to the
  service principal's object ID, which we expect to equal `sub`. BE-9.08 checks this with `scripts/test-token.sh`;
  if the two differ, the e2e owner on test is created again (test data only).
- Start-up fails if a BFF client is configured whose issuer differs from the resource server's issuer. Both
  channels must produce the same `iss`.

### 2.3 Sign-in flow (Authorization Code + PKCE, confidential client)

1. The SPA navigates to `GET /api/auth/login?returnTo=/goals/123`.
2. The backend validates `returnTo` (§3.1). If the request is already authenticated (a session, or the development
   identity in `local`), it answers `302` to `returnTo`. Otherwise it creates a **pre-login session** (10 minutes
   idle), stores `returnTo` in it and answers `302 /api/auth/oauth2/authorization/oidc`.
3. Spring Security stores the authorization request (`state`, `nonce`, PKCE `code_verifier`) in the session and
   answers `302` to the provider's `authorization_endpoint`. The request carries `response_type=code`,
   `scope=openid profile`, an S256 `code_challenge` and `redirect_uri={baseUrl}/api/auth/login/oauth2/code/oidc`.
   PKCE is not automatic for confidential clients in Spring Security 7.2 (`DefaultOAuth2AuthorizationRequestResolver`
   applies it only to public clients or with `requireProofKey`), so the resolver adds it explicitly.
4. Entra signs the user in (sign-up is disabled at the user flow, B-8) and sends the browser to the callback with
   `?code&state` (`response_mode=query`; `form_post` would need a `SameSite=None` cookie).
5. The callback exchanges the code: client secret plus `code_verifier`, ID token validated (signature, `iss`, `aud`,
   `exp`, `nonce`). The session ID is rotated (session fixation), the idle timeout is restored to the normal value
   (§2.7) and the browser gets `302` to `returnTo` (default `/`).
6. On any failure (`error=access_denied`, `state` mismatch, failed token exchange, missing subject claim) the
   browser gets `302 /?authError=<code>`, **never** a `401` (§3.1), so the SPA cannot loop between the provider and
   the app.
7. The owner is created just in time by the first API call (`/me`), as today.

The session holds the security context: an `OAuth2AuthenticationToken` with the `OidcUser`, which includes the ID
token needed for logout. **No access or refresh token is kept** (BFF-2): authorized clients go to a no-op repository,
because the backend calls no API on the user's behalf.

### 2.4 Session store (Spring Session JDBC)

- Dependency `spring-boot-starter-session-jdbc` (Apache-2.0, Boot-managed); THIRD-PARTY-NOTICES updated.
- **V120 `session_create_spring_session.sql`**: the PostgreSQL schema from the Spring Session 4.2.0 jar
  (`org/springframework/session/jdbc/schema-postgresql.sql`), reviewed like any other migration, with two changes:
  - Names follow PLAN-DATABASE §4: `pk_spring_session`, `ux_spring_session_session_id`,
    `ix_spring_session_expiry_time`, `ix_spring_session_principal_name`, `pk_spring_session_attributes`,
    `fk_spring_session_attributes_session` (`ON DELETE CASCADE`). Spring Session's queries do not refer to constraint
    names.
  - `attribute_bytes` is `JSONB` instead of `BYTEA` (BFF-4).

  The tables (`spring_session`, `spring_session_attributes`) stay framework tables (PLAN-DATABASE §3, `framework`
  row) with no owner FK. `principal_name` holds the subject claim, so account deletion (BE-9.1x) can end the owner's
  sessions.
- `spring.session.jdbc.initialize-schema: never` (Flyway owns the schema), `table-name: spring_session` (resolved
  through the `atlas` search path), and the expired-session clean-up keeps its default of every minute. Clean-up is
  DML only, so it fits the DML-only runtime role of ADR-0008/D-4.
- **JSON attributes (BFF-4):** a `springSessionConversionService` maps attributes to JSON with Jackson 3 and
  `SecurityJacksonModules` (Spring Security 7.2: core, web and OAuth2 client mixins, allow-listed polymorphic types).
  Custom insert and update SQL casts to `jsonb`, as in the Spring Session JDBC reference. An attribute that cannot be
  read (for example after an upgrade changes a type) is treated as absent and logged at `WARN`: the user gets `401`
  and signs in again, never `500`. If the BE-9.00 check fails, the fallback is JDK serialization with a verbatim
  `BYTEA` table, the same unreadable-means-absent rule, and a note in the threat model.
- Session cookie, configured through Boot's `server.servlet.session.cookie.*`, which Spring Session uses:
  `__Host-atlas-session`, `HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, no `Domain`, no `Max-Age`.
  - `Lax` is required: the callback in §2.3 step 4 is a cross-site top-level `GET`, and the cookie must come with it.
  - `local` creates no sessions (no provider), so it needs no override. A local IdP (Keycloak) would need HTTPS or
    an override, which is documented but not built.

### 2.5 CSRF

- `csrf.spa()` semantics: `CookieCsrfTokenRepository` with an `XSRF-TOKEN` cookie readable by JavaScript
  (`SameSite=Lax`, `Path=/`, `Secure` when the request is secure), and BREACH-masked tokens in responses. The token
  is loaded on every request, so **the first response of the browser chain sets the cookie**, as FQ-22 assumed. It
  is replaced after sign-in and logout.
- **The token is accepted only from the `X-XSRF-TOKEN` header**, never from a `_csrf` form parameter (BFF-5). This
  takes a small handler instead of the built-in one, which falls back to the parameter.
  - Why: `test.myatlas.dev` is same-site with `myatlas.dev`, so a compromised test page could plant ("toss") an
    `XSRF-TOKEN` cookie for the parent domain and submit a form. A form cannot set the header, and a cross-origin
    `fetch` with it fails the CORS preflight.
  - Together with the `__Host-` session cookie, which no subdomain can overwrite, this closes the sibling-subdomain
    path.
- Exempt (no ambient credential): requests in the bearer chain, and requests with `X-Atlas-Dev-User` while the
  development identity is enabled. Local e2e sends that header on page and API requests, so `atlas` e2e needs no
  change. `npm start` without the header still exercises the real CSRF path.
- A rejected token gives `403` Problem Details with the new code **`CSRF_REJECTED`** (API-CONTRACT §4: new codes may
  be added). It is never a `401`, because the session is still valid.

### 2.6 Sign-out (RP-initiated logout, CSP-compatible)

`POST /api/auth/logout` (CSRF required) does the following:

- invalidates the session (the row is deleted);
- expires `__Host-atlas-session`;
- replaces the `XSRF-TOKEN` cookie;
- answers `200 {"logoutUrl": …}` (§3.3).

The SPA then navigates to `logoutUrl`, which is Entra's `end_session_endpoint` from discovery, with `id_token_hint`,
`client_id` and `post_logout_redirect_uri={baseUrl}/`. A `302` would not work: the SPA calls logout with `fetch`,
and `connect-src 'self'` blocks following a redirect to `ciamlogin.com` (BFF-6). Without an IdP session (development
identity, or no session), `logoutUrl` is `null`. Logout is idempotent.

### 2.7 Session lifetime and limits

- Idle timeout `spring.session.timeout`, default **30 min**; absolute lifetime
  `atlas.security.session.absolute-timeout`, default **12 h** (BFF-3; OWASP ASVS v4 3.3.2, level 2). A small filter
  invalidates a session older than the absolute lifetime, which gives `401` and a new sign-in. With an active Entra
  session, the new sign-in is a redirect round trip without a prompt.
- Pre-login sessions (§2.3 step 2) idle out after **10 min**, so repeated calls to `/api/auth/login` leave only
  short-lived rows, which the per-minute clean-up deletes.
- Security events are logged without tokens, codes or names (§13.2): `auth.sign-in.succeeded` with the owner ID,
  `auth.sign-in.failed` with the `authError` code and the provider's error code (for example `AADSTS7000222`, an
  expired client secret), and `auth.signed-out`.

### 2.8 Configuration and start-up guards

| Property (environment variable) | Value | Where |
|---|---|---|
| `spring.security.oauth2.client.registration.oidc.client-id` (`SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID`) | Client ID of `atlas-web-test` / `atlas-web` | infra overlay (not secret) |
| `…registration.oidc.client-secret` (`SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_SECRET`) | Key Vault `atlas-web-client-secret` | ExternalSecret |
| `spring.security.oauth2.client.provider.oidc.issuer-uri` (`SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI`) | Same value as the resource server's issuer | infra overlay |
| `…registration.oidc.scope` | `openid,profile` | `application.yaml` |
| `…registration.oidc.redirect-uri` | `{baseUrl}/api/auth/login/oauth2/code/{registrationId}` | `application.yaml` |
| `…provider.oidc.user-name-attribute` | `${atlas.security.subject-claim}` (so `principal_name` holds the owner key) | `application.yaml` |
| `atlas.security.subject-claim` (`ATLAS_SECURITY_SUBJECT_CLAIM`) | `oid` on test and prod, `sub` by default | infra overlay |
| `server.forward-headers-strategy` | `native` (explicit; Traefik ends TLS, so `{baseUrl}` must be `https://<host>`) | `application.yaml` |

Start-up fails (`BffGuard`, next to `ResourceServerGuard`) in these cases:

- `prod` without a client registration (the web cannot sign in);
- a registration other than `oidc`;
- a client issuer that differs from the resource-server issuer;
- the development identity enabled together with a client registration;
- a `__Host-` session cookie that is not `Secure`.

`test` runs without the client until the infra overlay sets it.

## 3. API contract (answers FQ-22)

`/api/auth/**` are browser navigation and session endpoints: they are documented here and in API-CONTRACT, and left
out of the OpenAPI snapshot (`springdoc.paths-to-exclude`, BFF-8). `GET /api/v1/me` is in the snapshot.

### 3.1 `GET /api/auth/login[?returnTo=]`

- `returnTo` is optional; the default is `/`.
- It is accepted if it is a relative SPA path, which means all of the following hold:
  - it starts with exactly one `/`;
  - it has no `\` and no control or whitespace characters;
  - it has no scheme or authority;
  - it does not start with `/api/`;
  - it has at most 512 characters.

  Anything else is replaced by `/` (no error page during a navigation) and logged at `DEBUG`.

| Situation | Response |
|---|---|
| Not signed in, client configured | `302 /api/auth/oauth2/authorization/oidc` (pre-login session with `returnTo`) |
| Already signed in, or development identity enabled | `302 <returnTo>` |
| No client configured and no development identity | `404 RESOURCE_NOT_FOUND` |

Callback outcomes (`/api/auth/login/oauth2/code/oidc`, called only by the provider): success gives
`302 <returnTo>`. Failure gives `302 /?authError=access_denied` (the user cancelled) or `302 /?authError=sign_in_failed`
(anything else). The `authError` codes are contract values.

### 3.2 `GET /api/v1/me`

`200 {"displayName": "Mara"}`, or `{"displayName": null}`, or `401 UNAUTHENTICATED`. `displayName` comes from the
`name` claim of the OIDC user or the JWT, trimmed to at most 200 characters, and is `null` if absent (always `null`
for the development identity). No Atlas table stores it; the ID token in the session row holds it until the session ends. The call creates the
owner just in time. It works on both chains and sets the `XSRF-TOKEN` cookie on the browser chain. The schema is
`Me` with tag `Profile`; the change is additive.

### 3.3 `POST /api/auth/logout`

Needs the `X-XSRF-TOKEN` header. Answers `200 {"logoutUrl": "https://<tenant>.ciamlogin.com/<tenant>/oauth2/v2.0/logout?id_token_hint=…&client_id=…&post_logout_redirect_uri=https%3A%2F%2Fmyatlas.dev%2F"}`,
or `{"logoutUrl": null}`. Without the header, or with a wrong one, it answers `403 CSRF_REJECTED`.

### 3.4 Cookies

| Cookie | Content | Attributes | Lifecycle |
|---|---|---|---|
| `__Host-atlas-session` | Opaque session ID | `HttpOnly; Secure; SameSite=Lax; Path=/` | Set when sign-in starts, rotated on success, expired at logout or timeout |
| `XSRF-TOKEN` | CSRF token | readable by JavaScript; `Secure` outside `local`; `SameSite=Lax; Path=/` | Set on the first browser response, replaced after sign-in and logout |

## 4. Decisions for the owner (recommended defaults)

| ID | Decision | Recommended default | Alternative and trade-off |
|---|---|---|---|
| BFF-1 | Owner key claim | Configurable `atlas.security.subject-claim`; `oid` on test and prod | Keep `sub` (ADR-0005 §5 as written): web and native would map to different owners in Entra. Or derive the session's owner from an API access token: this keeps tokens in the session and adds a token call |
| BFF-2 | Tokens kept by the BFF | Only the ID token (for logout); scopes `openid profile`; no `offline_access`, no API scope | Keep access and refresh tokens: only useful if the backend calls an API for the user, which it does not. The runbook §2.1 permissions `offline_access` and `access_as_user` can be dropped |
| BFF-3 | Session lifetime | Idle 30 min, absolute 12 h (ASVS L2) | Idle 8 h: fewer sign-in round trips, but a weaker baseline for financial and health data. The SPA's `401` redirect loses unsaved form input either way |
| BFF-4 | Attribute format | JSON (`jsonb`) through `SecurityJacksonModules`; unreadable means signed out | JDK serialization (`BYTEA`, DDL verbatim): no custom SQL, but deserializing database bytes widens a database compromise towards code execution and breaks more easily on upgrades |
| BFF-5 | CSRF cookie and token source | `XSRF-TOKEN` (as FQ-22, no frontend change), header-only, bearer and the local dev header exempt | `__Host-XSRF-TOKEN`: closes cookie tossing at the cookie level too, but needs a frontend change and `Secure` cookies on `http://localhost`, which WebKit (in the local e2e matrix) may refuse |
| BFF-6 | Logout response | `200 {logoutUrl}`; the SPA navigates | `302` to the provider: fails under `fetch` and `connect-src 'self'`; a form `POST` would need `form-action` to allow `ciamlogin.com` |
| BFF-7 | Sign-in failure | `302 /?authError=access_denied\|sign_in_failed`; the SPA shows a message and a sign-in button instead of redirecting | `401` or a JSON error page: the SPA would loop, or the user would land on raw JSON |
| BFF-8 | `/api/auth/**` in OpenAPI | Excluded; documented in API-CONTRACT; `/me` included | Include them: they are navigation endpoints with `302` responses and generate no useful client code |
| BFF-9 | Pre-login sessions | 10 min idle | Store the authorization request in an encrypted cookie: no database row before sign-in, but more code and key management |
| BFF-10 | When the client is required | `prod` must have it; `test` optional until the infra overlay sets it | Required on `test` too: blocks backend releases until INF-9.1 values are wired |

## 5. Items

One PR (`feat/phase-9-bff-session`), one commit per item, as in Phases 6 and 7. Every commit passes `./mvnw verify`.

| ID | Item | Done when |
|---|---|---|
| BE-9.00 | This plan; local framework check (at most half a day, folded into BE-9.02 if green): `SecurityJacksonModules` round-trips an `OAuth2AuthenticationToken` with `DefaultOidcUser` and an `OAuth2AuthorizationRequest` through `jsonb`; Spring Session JDBC runs on Flyway-created tables; the stub OIDC provider (§6) drives a full login in MockMvc; Entra docs confirm that `end_session_endpoint` accepts `id_token_hint` and `post_logout_redirect_uri` | Plan approved (§4); findings recorded here (§4a) |
| BE-9.01 | Owner key claim (§2.2): `atlas.security.subject-claim`; `AuthenticatedSubject` for JWT and OIDC users; the development identity writes the claim | Unit tests for both principal types and the missing claim (`401`); IT: a bearer token and a session with the same `oid` but different `sub` resolve to one owner |
| BE-9.02 | Session store (§2.4): starter, V120, JSON conversion and SQL, unreadable-means-absent, session cookie, `initialize-schema: never` | `SessionStoreIT`: a JSON row round-trips, a corrupted row gives `401` (not `500`), the row has no access or refresh token, and expired rows are cleaned up. `SessionStoreConstraintsIT` covers `ux_`/`fk_` (`ConstraintCoverageIT`); `MigrationIT` green; THIRD-PARTY-NOTICES |
| BE-9.03 | Two chains and CSRF (§2.1, §2.5): routing by `Authorization`, header-only handler, exemptions, `CSRF_REJECTED` | `SecurityIT` CSRF matrix (§6); bearer tests unchanged and green; local check with `atlas` `npm start` (writes carry `X-XSRF-TOKEN`) |
| BE-9.04 | Sign-in (§2.3, §3.1): `GET /api/auth/login`, `returnTo` validation, PKCE S256, callback, ID rotation, `authError` redirects, no-op authorized-client repository, `BffGuard`, `server.forward-headers-strategy: native` | `BffLoginIT` against the stub provider: full flow, PKCE and `nonce` checked by the stub, open-redirect cases, failure codes, `https` `redirect_uri` behind `X-Forwarded-Proto`; `BffGuardTest` |
| BE-9.05 | `GET /api/v1/me` (§3.2) in `profile` | `MeIT` (session, bearer, development identity, `401`, just-in-time owner); snapshot updated (additive); `SecurityIT` covers it through the snapshot |
| BE-9.06 | Logout (§2.6, §3.3): JSON success handler built on Spring's OIDC client-initiated logout URL builder | `LogoutIT`: row deleted, cookies expired, `logoutUrl` with `id_token_hint` and `post_logout_redirect_uri`, `null` without an IdP session, `403` without the header, idempotent |
| BE-9.07 | Lifetime and limits (§2.7): idle and absolute timeouts, pre-login 10 min, security event logs | `SessionLifetimeIT` with a fixed `Clock`; a log assertion that no token or code is logged |
| BE-9.08 | Configuration and rollout: README "Configuration" and "Sign-in (BFF)"; infra hand-off values (§7); the owner verifies on test after the infra overlay change | On `test.myatlas.dev`: sign in as the owner; `/me` shows the display name; a write succeeds with XSRF; logout ends the Entra session; `npm run e2e:test-stage` (bearer) still green; app-only `oid` equals `sub`, or the e2e owner is recreated (§2.2) |
| BE-9.09 | Exit: docs and gate | ADR-0005 amendment (BFF-1…BFF-9); API-CONTRACT §1, §4 (`CSRF_REJECTED`), new §9.0 "Session and identity", §12–§13; PLAN-BACKEND §4.5 and §10 (replicas now share sessions); PLAN-DATABASE (V120, framework tables); DOMAIN-MODULES (`/me` in `profile`); roadmap |

## 6. Tests

- **Stub OIDC provider** (test sources only, JDK `HttpServer`, no new dependency). It serves discovery, JWKS, an
  authorize endpoint and a token endpoint, and advertises an `end_session_endpoint`. It signs ID tokens with the
  `TestJwt` key and checks the client secret, the PKCE verifier, the `redirect_uri` and the single use of each code.
  Its URL is set before the context starts, because Boot resolves `issuer-uri` at start-up.
- **CSRF matrix (`SecurityIT`):**
  - for every unsafe operation in the snapshot, a session request without the header → `403 CSRF_REJECTED`; with
    only a `_csrf` parameter → `403`; with the header → not `403`;
  - bearer requests need no token and ignore a session cookie;
  - the `X-Atlas-Dev-User` exemption works only while the development identity is enabled.
- **Owner isolation with sessions:** one representative family (goals) through two session owners, in addition to
  the existing bearer matrix.
- `MigrationIT`, `ConstraintCoverageIT`, `ModularityTests`, `LayeringTests` and `OpenApiSnapshotIT` stay green.
  `scripts/perf-check.sh` is unchanged (bearer); the session adds two indexed reads and one update per browser
  request.

## 7. Cross-repository hand-offs

| To | What | When |
|---|---|---|
| `atlas-infra` (test, then prod in its own tenant) | Overlay: client ID, provider issuer (= resource-server issuer), `ATLAS_SECURITY_SUBJECT_CLAIM=oid`; ExternalSecret for `atlas-web-client-secret`. Optional: drop `offline_access` and `access_as_user` from `atlas-web-test` (BFF-2). The callback and post-logout URIs in runbook §2.1 already match. Backend egress to `*.ciamlogin.com` exists for JWKS; the token endpoint is on the same host | After BE-9.04 merges; the prod tenant with INF-9.1 (prod) |
| `atlas` | `auth: true` for test and prod builds. Sign-out: `POST /api/auth/logout`, then `location.assign(logoutUrl ?? '/')`, after which the SPA shows "signed out" instead of an automatic sign-in. On `?authError=` show a message and a sign-in button (no auto-redirect). Optionally pass `returnTo` with the current path. Handle `403 CSRF_REJECTED` (reload, then retry once). Generate the `Me` type from the snapshot. Local e2e needs no change | After BE-9.06 merges |

## 8. Risks

| Risk | Mitigation |
|---|---|
| Two owners for one person (pairwise `sub`) | BFF-1 (`oid`), the issuer-equality guard, and the IT with the same `oid` but different `sub` |
| Login loop between SPA and provider | The callback never answers `401` (BFF-7); the frontend does not auto-redirect on `authError` or after sign-out |
| Client secret expires (180 days) and sign-in breaks | Logged `auth.sign-in.failed` with the provider code; rotation runbook (INF-9.7); the bearer path keeps working |
| Session rows from unauthenticated `/api/auth/login` calls | 10-minute pre-login idle timeout and per-minute clean-up; edge rate limiting goes to the threat model (BE-9.4x/INF-9.8) |
| Session format changes on upgrade | Unreadable means signed out (`401`), never `500`; tested with a corrupted row |
| Same-site test subdomain | `__Host-` session cookie and header-only CSRF token (BFF-5) |
| Cookie-authenticated writes from a forged page | `SameSite=Lax` session cookie plus the CSRF header; JSON-only endpoints |

## 9. Gate 9.1 (web sign-in)

On the test stage, the owner signs in through Entra with sign-up disabled. The browser holds only
`__Host-atlas-session` and `XSRF-TOKEN`, no token is in browser storage, and the session row holds only the ID token (no access or refresh token). `/me` returns the
display name. Writes without the CSRF header get `403`. Logout ends both the backend session and the Entra session.
The bearer path (e2e) is unchanged. Sessions survive a backend restart. `atlas` runs with `auth: true` against test.
Every item in §5 is done with green CI. ADR-0005 and API-CONTRACT describe the delivered behaviour.

## 10. Rest of Phase 9 (planned when started)

| IDs | Item | Depends on |
|---|---|---|
| BE-9.10…9.19 | Account export and deletion (`/api/v1/account`, every table that exists then; deletion also ends sessions by `principal_name`); decision §4.1 on the Phase 7/8 modules | This part |
| BE-9.20…9.29 | Migrate-only mode for the PreSync Job and the two database roles (ADR-0008, INF-9.5, B-7, D-4) | — |
| BE-9.30…9.39 | Tracing and metrics export (W3C `traceparent`, `traceId` on `5xx`, FQ-21) | — |
| BE-9.40…9.49 | Threat model (with INF-9.8), production Entra configuration and the first prod release (INF-9.9) | All of the above |

## References

- ADR-0005; `phase-2-contract-review.md` FQ-22; `atlas` `docs/architecture/frontend.md` §14–§15 and
  `src/app/core/data-access/auth/atlas-session.ts`; `atlas-infra` `docs/runbooks/azure-environments.md` §2.1 and
  ADR-0008.
- Spring Security reference, CSRF for single-page applications:
  <https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html> (accessed 2026-12-23).
- Spring Session JDBC reference, JSON attributes and the clean-up job:
  <https://docs.spring.io/spring-session/reference/configuration/jdbc.html> (accessed 2026-12-23).
- Microsoft identity platform, ID token and access token claims (`sub` pairwise, `oid` stable):
  <https://learn.microsoft.com/en-us/entra/identity-platform/id-token-claims-reference>,
  <https://learn.microsoft.com/en-us/entra/identity-platform/access-token-claims-reference> (accessed 2026-12-23).
- OWASP ASVS 4.0.3 V3.3 (session timeout); RFC 9700; IETF draft OAuth 2.0 for Browser-Based Applications (BFF).
