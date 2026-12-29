# Phase 9, part 1 — public accounts and web sign-in through the backend (BFF) (BE-9.00…BE-9.09)

- Status: **BE-9.00…BE-9.07 merged 2026-12-25 (PR #46) and running on test since 2026-12-27**; BE-9.08 README and
  external checks on test done; the owner's checks on test passed 2026-12-28, and the CI e2e run is green since
  2026-12-29 after the `logout_hint` fix (§4a). BE-9.09 exit docs done 2026-12-28 (ADR-0005 amendment,
  API-CONTRACT §9.0, PLAN-BACKEND, PLAN-DATABASE §6.3h, DOMAIN-MODULES). Gate 9.1 is met except the restart check
  (§9).
  Planned 2026-12-23. Revised the same day for public sign-up (§2.9). The owner decided
  BFF-11…BFF-13 on 2026-12-23 and asked to keep the first working version simple:
  - Entra's hosted pages;
  - email with password only;
  - account deletion as the last step before the store submission;
  - no IP limit on any stage;
  - automated e2e with an owner-created e2e user;
  - legal texts later.

  BFF-1…BFF-10 approved with the recommended defaults on 2026-12-24 (§4, §4a).
- Product requirement (owner, 2026-12-23): Atlas is published on the web, the App Store and Google Play, so **anyone
  can create an account**, then sign in and sign out. This replaces B-8 ("sign-up disabled, the owner account is
  created by an admin"). Data stays private per owner, and there is still no sharing between users.
- Scope: public sign-up, sign-in and sign-out for the web through the BFF under `/api/auth/**`, `GET /api/v1/me`,
  the CSRF cookie and the Spring Session JDBC store. This answers FQ-22 (`phase-2-contract-review.md` §2) and implements ADR-0005 §3. Every other Phase 9 item
  (account export/deletion, migrate-only mode, tracing/metrics, threat model, prod promotion) is planned separately
  (§10).
- Spec: `project-instruction.md` §13.1 (OIDC, BFF for the web, HttpOnly secure cookies with CSRF, no test identity in
  production), §13.2 (no tokens or personal data in logs; explicit data export and account deletion), §17.2
  (security tests). Decisions: ADR-0005, PLAN-BACKEND B-1, B-2 and B-8 (revised, §2.9).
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
| Accounts | Planned with sign-up disabled (B-8): only accounts an admin creates in Entra could sign in |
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
- Bearer clients are unaffected: the test-stage e2e suite until it signs in as the e2e user (§6), scripts such as
  `scripts/perf-check.sh`, and the native client from Phase 10.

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

### 2.3 Sign-in and sign-up flow (Authorization Code + PKCE, confidential client)

1. The SPA navigates to `GET /api/auth/login?returnTo=/goals/123` ("Sign in") or `GET /api/auth/signup` ("Create
   account", §2.9).
2. The backend validates `returnTo` (§3.1). If the request is already authenticated (a session, or the development
   identity in `local`), it answers `302` to `returnTo`. Otherwise it creates a **pre-login session** (10 minutes
   idle), stores `returnTo` in it and answers `302 /api/auth/oauth2/authorization/oidc`.
3. Spring Security stores the authorization request (`state`, `nonce`, PKCE `code_verifier`) in the session and
   answers `302` to the provider's `authorization_endpoint`. The request carries `response_type=code`,
   `scope=openid profile`, an S256 `code_challenge` and `redirect_uri={baseUrl}/api/auth/login/oauth2/code/oidc`;
   a sign-up also carries `prompt=create`, so Entra opens the sign-up form instead of the sign-in form.
   PKCE is not automatic for confidential clients in Spring Security 7.2 (`DefaultOAuth2AuthorizationRequestResolver`
   applies it only to public clients or with `requireProofKey`), so the resolver adds it explicitly.
4. Entra's hosted pages sign the user in, or sign a new user up (email verified by a one-time code, password, display
   name; §2.9), and send the browser to the callback with `?code&state` (`response_mode=query`; `form_post` would need
   a `SameSite=None` cookie). A new account and a returning one look the same to the backend.
5. The callback exchanges the code: client secret plus `code_verifier`, ID token validated (signature, `iss`, `aud`,
   `exp`, `nonce`). The session ID is rotated (session fixation), the idle timeout is restored to the normal value
   (§2.7) and the browser gets `302` to `returnTo` (default `/`).
6. On any failure (`error=access_denied`, `state` mismatch, failed token exchange, missing subject claim) the
   browser gets `302 /sign-in?authError=<code>`, **never** a `401` (§3.1), so the SPA cannot loop between the provider and
   the app.
7. The owner is created just in time by the first API call (`/me`), as today. For a new account the SPA's
   `startGuard` then opens onboarding (`/welcome`).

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
`client_id` and `post_logout_redirect_uri={baseUrl}/`. When the ID token carries Entra's optional `login_hint` claim,
the URL also carries it as `logout_hint`; without it Entra asks "Pick an account" before it signs out (found on test,
2026-12-28, §4a). A `302` would not work: the SPA calls logout with `fetch`,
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
  expired client secret), `auth.signed-out`, and `auth.session.expired` when the absolute lifetime ends a session.

### 2.8 Configuration and start-up guards

| Property (environment variable) | Value | Where |
|---|---|---|
| `spring.security.oauth2.client.registration.oidc.client-id` (`SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_ID`) | Client ID of `atlas-web-test` / `atlas-web` | infra overlay (not secret) |
| `…registration.oidc.client-secret` (`SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_OIDC_CLIENT_SECRET`) | Key Vault `atlas-web-client-secret` | ExternalSecret |
| `spring.security.oauth2.client.provider.oidc.issuer-uri` (`SPRING_SECURITY_OAUTH2_CLIENT_PROVIDER_OIDC_ISSUER_URI`) | Same value as the resource server's issuer | infra overlay |
| `…registration.oidc.scope` | `openid,profile` | code (`BffClientConfiguration`; not configurable) |
| `…registration.oidc.redirect-uri` | `{baseUrl}/api/auth/login/oauth2/code/{registrationId}` | code (`BffClientConfiguration`; not configurable) |
| `…provider.oidc.user-name-attribute` | the value of `atlas.security.subject-claim` (so `principal_name` holds the owner key) | code (`BffClientConfiguration`) |
| `atlas.security.subject-claim` (`ATLAS_SECURITY_SUBJECT_CLAIM`) | `oid` on test and prod, `sub` by default | infra overlay |
| `server.forward-headers-strategy` | `native` (explicit; Traefik ends TLS, so `{baseUrl}` must be `https://<host>`) | `application.yaml` |

Start-up fails (`BffGuard`, next to `ResourceServerGuard`) in these cases:

- `prod` without a client registration (the web cannot sign in);
- a registration other than `oidc`;
- a client issuer that differs from the resource-server issuer;
- the development identity enabled together with a client registration;
- a client registration without `provider.oidc.issuer-uri`;
- a `__Host-` session cookie that is not `Secure`, has a path other than `/` or sets a domain.

`test` runs without the client until the infra overlay sets it.

### 2.9 Public sign-up and the account lifecycle (BFF-11…BFF-13)

Atlas is a public app on the web, the App Store and Google Play: anyone can create an account. The data model has
been owner-scoped from the start (PLAN-BACKEND B-8, ADR-0004), so only the provider setting and the entry points
change. There is still no sharing between users (`project-instruction.md` §2.3 non-goals).

- **Where the forms are (BFF-11, decided 2026-12-23).** Sign-up, sign-in, email verification and password reset are
  the Microsoft-hosted pages of the Entra user flow. They carry the Atlas branding (logo and colours; the privacy and
  terms links follow with the legal texts), set up in `atlas-infra` runbook §2.1. Atlas never receives a password.
  - The web reaches these pages through the BFF.
  - The native apps (Phase 10) reach them through the system browser with PKCE (ADR-0005 §4).
  - Both use the same user flow (several app registrations can share one), so one `oid` is one owner on every
    device (BFF-1).
- **Entry points.** The SPA's public page `/sign-in` has two buttons:
  - "Create account" calls `GET /api/auth/signup`. It works like `/api/auth/login`, and the authorization request
    also carries `prompt=create`, which opens the sign-up form directly. BE-9.00 checks that the external tenant
    honours `prompt=create`. If it does not, the parameter is dropped and both buttons open the hosted sign-in page,
    whose "No account? Create one" link starts sign-up.
  - "Sign in" calls `GET /api/auth/login`.
- **What sign-up collects.** The email address (the sign-in name, verified with a one-time code), a password and a
  display name. The display name becomes the `name` claim, which `/me` returns. Nothing else is collected (no phone,
  no birth date). The backend stores none of these values: the owner row holds only the issuer and the subject claim
  (§2.2).
- **First sign-in.** `/me` creates the owner just in time. The SPA's `startGuard` then opens onboarding, as it does
  today.
- **Sign-in methods at launch (BFF-12, decided 2026-12-23).** Email with password, with self-service password reset on the hosted page.
  There is no social login. App Store guideline 4.8 requires an equivalent privacy-focused login service (in
  practice Sign in with Apple) only when an app uses a third-party or social login. An app that uses only its own
  account system is exempt. External ID supports Google, Facebook and Apple federation, so they can be added later;
  Apple must come with the first social provider.
- **Account deletion is a store requirement (BFF-13, decided 2026-12-23).** The owner scheduled it as the **last
  step before the first App Store and Google Play submission**. The first working web version does not include it.
  - App Store guideline 5.1.1(v): an app that supports account creation must also offer account deletion within the
    app.
  - Google Play: the app must offer an in-app path to delete the account and its data, and a web link where users
    can request deletion.

  Account export and deletion (BE-9.10…9.19) therefore block the first store submission. Until then, the owner
  handles a deletion request by hand (GDPR Art. 17): delete the Entra user and the owner's rows. Deletion removes the owner's data and ends their sessions (`principal_name`, §2.4). It also deletes the
  Entra user through Microsoft Graph (`DELETE /users/{oid}`). Otherwise the email address stays with the provider,
  and the person could sign in again and get a new, empty owner. App-only deletion needs the Graph application
  permission `User.ReadWrite.All` (the least-privileged option Microsoft lists for this call), so the credential is
  isolated and planned with BE-9.1x. Entra keeps a deleted user restorable for 30 days.
- **Abuse.** Open sign-up lets anyone create accounts and data.
  - Entra verifies the email address at sign-up and has built-in brute-force protection.
  - Atlas adds rate limits on `/api/auth/**` at the Ingress (infra hand-off, §7) and a weekly look at new sign-ups
    (`auth.sign-in.succeeded` for new owners, §2.7). The per-owner list limits are reviewed in the threat model
    (BE-9.4x).
  - Paid fraud protection (the Arkose Labs and HUMAN integrations that Microsoft lists) is added only if abuse
    appears.
  - The first 50,000 monthly active users are free; above that, Entra bills per active user through the linked
    subscription, which the existing budget alerts cover (`atlas-infra` ADR-0009).
- **No IP limit on any stage (owner, 2026-12-23).** Test's NSG opens 80 and 443 to the Internet (`atlas-infra`
  INF-9.11), and prod is open from the start. Opening test exposes nothing new:
  - the Ingress routes only `/` (static SPA) and `/api`;
  - `/api/**` requires authentication since Phase 3;
  - the OpenAPI document and the development identity are off outside `local`;
  - SSH and the Kubernetes API stay restricted.

  Anyone can then sign up on test as on prod. Test data is disposable, and test has its own tenant.
- **Legal (deferred by the owner, 2026-12-23).** The privacy policy, terms of use and imprint are a
  production-readiness step (`atlas` production-readiness §1.8), not part of the first working version. When they
  exist, they are linked from `/sign-in`, from the hosted Entra pages and from the store listings. Whether each
  owner's accepted terms version is recorded is decided with them.

## 3. API contract (answers FQ-22)

`/api/auth/**` are browser navigation and session endpoints: they are documented here and in API-CONTRACT, and left
out of the OpenAPI snapshot (`springdoc.paths-to-exclude`, BFF-8). `GET /api/v1/me` is in the snapshot.

### 3.1 `GET /api/auth/login[?returnTo=]` and `GET /api/auth/signup[?returnTo=]`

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
| Not signed in, client configured | `302 /api/auth/oauth2/authorization/oidc` (pre-login session with `returnTo`; for `signup` also a flag that adds `prompt=create`) |
| Already signed in, or development identity enabled | `302 <returnTo>` |
| No client configured and no development identity | `404 RESOURCE_NOT_FOUND` |

Callback outcomes (`/api/auth/login/oauth2/code/oidc`, called only by the provider): success gives
`302 <returnTo>`. Failure gives `302 /sign-in?authError=access_denied` (the user cancelled) or
`302 /sign-in?authError=sign_in_failed` (anything else). The `authError` codes are contract values. Both endpoints
behave the same; only the page Entra opens first differs.

### 3.2 `GET /api/v1/me`

`200 {"displayName": "Mara"}`, or `{"displayName": null}`, or `401 UNAUTHENTICATED`. `displayName` comes from the
`name` claim of the OIDC user or the JWT, trimmed to at most 200 characters, and is `null` if absent (always `null`
for the development identity). No Atlas table stores it; the ID token in the session row holds it until the session ends. The call creates the
owner just in time. It works on both chains and sets the `XSRF-TOKEN` cookie on the browser chain. The schema is
`Me` with tag `Profile`; the change is additive.

### 3.3 `POST /api/auth/logout`

Needs the `X-XSRF-TOKEN` header. Answers `200 {"logoutUrl": "https://<tenant>.ciamlogin.com/<tenant>/oauth2/v2.0/logout?id_token_hint=…&client_id=…&post_logout_redirect_uri=https%3A%2F%2Fmyatlas.dev%2F"}`,
or `{"logoutUrl": null}`. The URL ends with `&logout_hint=…` when the ID token has a `login_hint` claim. Without the
header, or with a wrong one, it answers `403 CSRF_REJECTED`.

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
| BFF-7 | Sign-in failure | `302 /sign-in?authError=access_denied\|sign_in_failed`; the public sign-in page shows a message and its buttons instead of redirecting | `401` or a JSON error page: the SPA would loop, or the user would land on raw JSON |
| BFF-8 | `/api/auth/**` in OpenAPI | Excluded; documented in API-CONTRACT; `/me` included | Include them: they are navigation endpoints with `302` responses and generate no useful client code |
| BFF-9 | Pre-login sessions | 10 min idle | Store the authorization request in an encrypted cookie: no database row before sign-in, but more code and key management |
| BFF-10 | When the client is required | `prod` must have it; `test` optional until the infra overlay sets it | Required on `test` too: blocks backend releases until INF-9.1 values are wired |
| BFF-11 | Public sign-up and its forms (§2.9; revises B-8) | **Decided 2026-12-23 (owner).** Self-service sign-up enabled in the Entra user flow; Microsoft-hosted, Atlas-branded sign-up, sign-in and password-reset pages; `GET /api/auth/signup` adds `prompt=create` | Own forms through Entra's native authentication API: in-app look, but Atlas code then handles passwords and one-time codes, browser apps need a verified custom URL domain behind Azure Front Door (a paid reverse proxy), and the BFF and native apps each need their own form flows. Sign-up stays disabled: every user created by hand, which rules out a public store app |
| BFF-12 | Sign-in methods at launch | **Decided 2026-12-23 (owner).** Email with password (plus password reset); no social login, so App Store guideline 4.8 does not apply | Email one-time code only (no password): simpler for users, but every sign-in waits for an email. Google or Apple login: fewer passwords, but Sign in with Apple becomes mandatory with any other social provider, and each provider is another app registration and secret to rotate |
| BFF-13 | Account deletion scope | **Decided 2026-12-23 (owner):** the last step before the first store submission. In-app deletion plus a web deletion link; deletes Atlas data, sessions and the Entra user (Graph, isolated credential), planned in BE-9.1x | Delete only Atlas data and leave the Entra user: no Graph permission, but the email stays at the provider and signing in again creates an empty account |

### 4a. Findings (BE-9.00, 2026-12-24)

The owner started implementation on 2026-12-24 after finishing the Entra test-tenant setup (runbook §2.1 and §2.2,
browser check passed). This approves BFF-1…BFF-10 as recommended above.

- **JSON round trip through `jsonb`: works, with two allow-list additions.** `SecurityJacksonModules` round-trips
  `SecurityContextImpl` with an `OAuth2AuthenticationToken`/`DefaultOidcUser` and an `OAuth2AuthorizationRequest`.
  Spring Security's type allow-list rejects two value types that real ID tokens carry: the `iss` claim is a
  `java.net.URL` (`OidcIdTokenDecoderFactory` converts it), and claims built with `List.of`/`Map.of` are
  `java.util.ImmutableCollections$…`. `JsonSessionAttributes` adds exactly these two; everything else outside the
  allow-list still reads as absent (`JsonSessionAttributesTest`).
- **Spring Session JDBC on Flyway tables: works.** V120 creates lowercase tables with the PLAN-DATABASE names and
  `attribute_bytes jsonb`. The insert and update queries wrap the parameter in `convert_from(?, 'UTF8')::jsonb`; reads
  need no change. Boot's own customizer resets the queries when it sets the table name, so ours runs last
  (`@Order(LOWEST_PRECEDENCE)`).
- **Expiry uses the system clock.** `JdbcIndexedSessionRepository` checks expiry and cleans up with `Instant.now()`,
  not a `Clock` bean. Idle-timeout tests therefore age rows in the database; only the absolute timeout (our own filter)
  uses the `Clock` bean.
- **Client registration built in code.** Boot maps `spring.security.oauth2.client.*` but cannot express the callback
  path, scopes and name attribute without defaults in `application.yaml`. A `ClientRegistrationRepository` bean (same
  condition as Boot's) takes Boot's mapped registration and fixes `redirect_uri`, `openid profile` and the subject
  claim, so the environment supplies only the client ID, secret and issuer. The user-info call is switched off: the
  ID token carries every claim Atlas needs.
- **Corrupted row and stored tokens:** the HTTP-level checks (`401` for an unreadable row, no access or refresh token
  in the row) need the session chain and the sign-in flow, so they run in BE-9.04 (`BffLoginIT`); BE-9.02 covers the
  repository level (`SessionStoreIT`).
- **Sign-in (BE-9.04).** Spring Security applies PKCE by itself only to public clients, so the authorization request
  resolver adds it (S256) for our confidential client and adds `prompt=create` for sign-up. With
  `forward-headers-strategy: native`, Tomcat trusts `X-Forwarded-Proto` only from internal addresses (Traefik), and
  `{baseUrl}` becomes `https://<host>` without a port. Logs use the SLF4J key-value API; ECS output nests the keys
  (`event.action`, `atlas.owner_id`, `atlas.auth_error`, `error.code`, `atlas.provider_error`). The provider's error
  description is never logged, only an `AADSTS…` code found in it. The guard refuses `prod` without the client, so the
  infra `prod` overlay must set the client values (INF-9.x) before this backend version reaches `prod`.
- **Sign-out (BE-9.06).** Spring Security's `OidcClientInitiatedLogoutSuccessHandler` builds the URL from the
  discovered `end_session_endpoint` with `id_token_hint` and `post_logout_redirect_uri`, but without `client_id`, so
  `SignOutHandlers` appends it, and `logout_hint` from the ID token's `login_hint` claim when present (added
  2026-12-28 after the account picker on test; `LogoutIT`). Spring Session expires the `__Host-` cookie with its configured attributes when the
  session is invalidated; Spring Security's `CsrfLogoutHandler` drops the old `XSRF-TOKEN`, and the response sets a
  new one.
- **Lifetime (BE-9.07).** `SessionLifetimeFilter` runs in the browser chain before the security context is loaded
  and compares the session's creation time plus `atlas.security.session.absolute-timeout` with the `Clock` bean; an
  expired session is invalidated, so the request continues anonymous (`401`) and Spring Session deletes the row and
  expires the cookie. Because the creation time is stored, `SessionLifetimeIT` ages the row (as for the idle timeout)
  rather than moving a fixed `Clock`. A started sign-in whose pre-login session has expired ends with
  `authError=sign_in_failed` (the authorization request is gone). A capture of the whole log over sign-up, sign-out
  and a failed token request shows no ID token, code, access or refresh token, client secret, display name or
  provider error description.
- **Test tenant (BE-9.08, 2026-12-28).** Test runs backend `main-afd1656fc689` with the client configured
  (`atlas-infra` #75, #76) and frontend `main-683d7b29ba3f` with `auth: true` (`atlas` #55, `atlas-infra` #77).
  Checked from outside without an account (curl and a headless browser):
  - `prompt=create` is honoured: "Create account" on `/sign-in` opens Entra's branded "Create account" form (email
    first), so the fallback in §2.9 is not needed. "Sign in" opens the sign-in form without `prompt`, with "No
    account? Create one".
  - The authorization request carries `scope=openid profile`, `code_challenge_method=S256`, `nonce` and
    `redirect_uri=https://test.myatlas.dev/api/auth/login/oauth2/code/oidc` (`https` behind Traefik).
  - A visitor without a session who opens `/destinations` lands on `/sign-in?returnTo=%2Fdestinations`. Both
    buttons carry the `returnTo`, and `authError=access_denied|sign_in_failed` shows its message. The browser then
    holds only `XSRF-TOKEN` (`Secure`, `SameSite=Lax`, readable by JavaScript), and local and session storage are
    empty. Starting a sign-in adds `__Host-atlas-session` (`HttpOnly; Secure; SameSite=Lax; Path=/`).
  - `GET /api/v1/me` without a session gives `401 UNAUTHENTICATED`. `POST /api/auth/logout` without the header
    gives `403 CSRF_REJECTED`, and with the header but no session it gives `200 {"logoutUrl":null}`. A write
    without a session gives `401` whether or not the header is sent, because the missing session is the problem
    (`ProblemResponses`). With a bearer token the browser chain is not involved.
  - Entra's discovery document advertises `end_session_endpoint`
    (`…/oauth2/v2.0/logout`), which `logoutUrl` uses.
  - Both `ATLAS_SECURITY_SUBJECT_CLAIM` (as infra sets it) and the canonical `ATLAS_SECURITY_SUBJECTCLAIM` bind to
    `atlas.security.subject-claim` in Boot 4.2.

  `oid` and `name` in a new account's ID token cannot be seen from outside. A successful sign-up shows both: the
  callback refuses an ID token without `oid` (`authError=sign_in_failed`), and `/me` returns `name`.
- **The owner's checks on test (2026-12-28).** Done with a new account and the e2e user:
  1. **Sign-up:** "Create account" on `/sign-in` → email, one-time code, password, display name → onboarding
     (`/welcome`). Passed.
  2. **`/me`:** `https://test.myatlas.dev/api/v1/me` shows the display name. Passed.
  3. **CSRF:** the browser holds only `__Host-atlas-session` and `XSRF-TOKEN`, and requests send `X-XSRF-TOKEN`
     and succeed. Writes succeed, as finishing onboarding and step 5 show. Passed.
  4. **Logout ends the Entra session:** after signing out, "Sign in" asks for the email again. Passed.
  5. **Same data:** signed in again, same data. Passed.
  6. **Password reset:** "Forgot password?" → code → new password → signed in, same data. Passed.
  7. **Bearer path:** with a token from `atlas-infra/scripts/test-token.sh`, `/api/v1/me` gives `200` and
     `scripts/perf-check.sh` stays green. Passed.
  8. **Owner ID:** the app-only token of `atlas-e2e-test` has `oid` = `sub`
     (`5ae888f9-3e6c-4efe-b83f-fbe4a6aa168a`), so its owner is unchanged and nothing has to be recreated (§2.2).
     Passed.
  9. **Test-stage e2e in CI:** the owner created the e2e user `e2e@myatlas.dev` and the `atlas` environment `test`
     with `ATLAS_E2E_EMAIL` and `ATLAS_E2E_PASSWORD`. The first run of `e2e-test-stage.yml` (run 52304362472)
     passed 11 of 12 tests: sign-in, `/sign-in`, the session API, XSRF rejection and the data specs. The sign-out
     teardown failed. After "Sign out", Entra showed "Pick an account — Which account do you want to sign out of?"
     and waited for a click. The test never returned to `/sign-in`, and real users see the same picker on every
     sign-out.

     Entra skips the picker only when the logout request carries `logout_hint` set to the ID token's optional
     `login_hint` claim. `id_token_hint` alone is not enough. The fix has three parts:
     - this backend appends `logout_hint` when the claim is present (`SignOutHandlers`, `LogoutIT`);
     - `atlas-infra` #79 documents enabling the optional ID-token claim `login_hint` on `atlas-web-test`
       (runbook §2.1, §2.3 step 8; an owner step in the Entra admin center);
     - `atlas` #58 makes the teardown pick the e2e user if the picker appears anyway, and records an
       `entra-account-picker` annotation, so CI does not depend on the claim.

     **Done 2026-12-29:** with `atlas` #58 merged, `e2e-test-stage.yml` is green. The owner turned on the
     `login_hint` claim, and test runs this backend (PR #47). Sign-out now goes straight back to `/sign-in`.
  10. **"Stay signed in?"** (found 2026-12-29): after the password, Entra asks "Stay signed in?" before it returns
      to Atlas. It is a tenant setting, not a backend one. `atlas-infra` #82 turns it off (runbook §2.1 step 6):
      the backend session decides how long a user stays signed in (BFF-3). The e2e sign-in passes either way.

## 5. Items

One PR (`feat/phase-9-bff-session`), one commit per item, as in Phases 6 and 7. Every commit passes `./mvnw verify`.

| ID | Item | Done when |
|---|---|---|
| BE-9.00 | This plan; local framework check (at most half a day, folded into BE-9.02 if green): `SecurityJacksonModules` round-trips an `OAuth2AuthenticationToken` with `DefaultOidcUser` and an `OAuth2AuthorizationRequest` through `jsonb`; Spring Session JDBC runs on Flyway-created tables; the stub OIDC provider (§6) drives a full login in MockMvc; Entra docs confirm that `end_session_endpoint` accepts `id_token_hint` and `post_logout_redirect_uri`; in the test tenant (after the infra user flow exists), an authorize URL with `prompt=create` opens the sign-up form and a new account's ID token carries `name` and `oid` | Plan approved (§4); findings recorded here (§4a) |
| BE-9.01 | Owner key claim (§2.2): `atlas.security.subject-claim`; `AuthenticatedSubject` for JWT and OIDC users; the development identity writes the claim | Unit tests for both principal types and the missing claim (`401`); IT: a bearer token and a session with the same `oid` but different `sub` resolve to one owner |
| BE-9.02 | Session store (§2.4): starter, V120, JSON conversion and SQL, unreadable-means-absent, session cookie, `initialize-schema: never` | `SessionStoreIT`: a JSON row round-trips, a corrupted row gives `401` (not `500`), the row has no access or refresh token, and expired rows are cleaned up. `SessionStoreConstraintsIT` covers `ux_`/`fk_` (`ConstraintCoverageIT`); `MigrationIT` green; THIRD-PARTY-NOTICES |
| BE-9.03 | Two chains and CSRF (§2.1, §2.5): routing by `Authorization`, header-only handler, exemptions, `CSRF_REJECTED` | `SecurityIT` CSRF matrix (§6); bearer tests unchanged and green; local check with `atlas` `npm start` (writes carry `X-XSRF-TOKEN`) |
| BE-9.04 | Sign-in and sign-up (§2.3, §2.9, §3.1): `GET /api/auth/login` and `GET /api/auth/signup` (`prompt=create`), `returnTo` validation, PKCE S256, callback, ID rotation, `authError` redirects, no-op authorized-client repository, `BffGuard`, `server.forward-headers-strategy: native` | `BffLoginIT` against the stub provider: full flow for both entry points (the stub records `prompt=create` only for sign-up), PKCE and `nonce` checked by the stub, open-redirect cases, failure codes, `https` `redirect_uri` behind `X-Forwarded-Proto`; `BffGuardTest` |
| BE-9.05 | `GET /api/v1/me` (§3.2) in `profile` | `MeIT` (session, bearer, development identity, `401`, just-in-time owner); snapshot updated (additive); `SecurityIT` covers it through the snapshot |
| BE-9.06 | Logout (§2.6, §3.3): JSON success handler built on Spring's OIDC client-initiated logout URL builder | `LogoutIT`: row deleted, cookies expired, `logoutUrl` with `id_token_hint` and `post_logout_redirect_uri`, `null` without an IdP session, `403` without the header, idempotent |
| BE-9.07 | Lifetime and limits (§2.7): idle and absolute timeouts, pre-login 10 min, security event logs | `SessionLifetimeIT` (stored session aged in the database); a log assertion that no token or code is logged |
| BE-9.08 | Configuration and rollout: README "Configuration" and "Sign-in (BFF)"; infra hand-off values (§7); the owner verifies on test after the infra overlay change | On `test.myatlas.dev`: a new account signs up from `/sign-in` (email code, password, display name) and lands in onboarding; sign out, then sign in again with the same account and get the same data; password reset works; `/me` shows the display name; a write succeeds with XSRF; logout ends the Entra session; `npm run e2e:test-stage` (bearer) still green; app-only `oid` equals `sub`, or the e2e owner is recreated (§2.2) |
| BE-9.09 | Exit: docs and gate | ADR-0005 amendment (BFF-1…BFF-13); API-CONTRACT §1, §4 (`CSRF_REJECTED`), new §9.0 "Session and identity", §12–§13; PLAN-BACKEND §4.5, §10 (replicas now share sessions) and B-8; PLAN-DATABASE (V120, framework tables); DOMAIN-MODULES (`/me` in `profile`); roadmap |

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
- **Test-stage e2e in CI (`atlas`, with BE-9.08).** Once test is open (INF-9.11) and the BFF runs there, the `atlas`
  test-stage suite runs on GitHub-hosted runners, not on the owner's workstation:
  - It signs in through the real flow: `/sign-in` → "Sign in" → Entra's hosted page → back with a session. It uses
    the e2e user, which the owner creates once in the test tenant (email with password). The credentials are in the
    `atlas` GitHub environment `test`.
  - It signs in once per run and reuses the session; a sign-out test signs in on its own.
  - It covers the `/sign-in` page, sign-out and every existing test-stage spec.
  - Sign-up cannot be automated, because it needs the emailed one-time code. The suite checks only that "Create
    account" opens the hosted sign-up form; the full sign-up stays a manual Gate 9.1 check.
  - The `atlas-e2e-test` client and `scripts/test-token.sh` then serve only API scripts (`scripts/perf-check.sh`, the
    smoke test's optional token check). Decide at the Phase 9 exit whether to retire them.

## 7. Cross-repository hand-offs

| To | What | When |
|---|---|---|
| `atlas-infra` (test, then prod in its own tenant) | User flow with **sign-up enabled** (email with password, display name collected) and Atlas company branding (privacy and terms links later), replacing the sign-up-disabled flow in runbook §2.1; no admin-created accounts. Test NSG 80/443 open to the Internet (INF-9.11, no IP limit on any stage). The e2e user in the test tenant (owner, once). Rate limits on `/api/auth/**` at the Ingress. Later, with BE-9.1x: an app registration with Graph `User.ReadWrite.All` for account deletion. Overlay: client ID, provider issuer (= resource-server issuer), `ATLAS_SECURITY_SUBJECT_CLAIM=oid`; ExternalSecret for `atlas-web-client-secret`. Optional: drop `offline_access` and `access_as_user` from `atlas-web-test` (BFF-2). The callback and post-logout URIs in runbook §2.1 already match. Backend egress to `*.ciamlogin.com` exists for JWKS; the token endpoint is on the same host | After BE-9.04 merges; the prod tenant with INF-9.1 (prod) |
| `atlas` | `auth: true` for test and prod builds. A public page `/sign-in` with "Create account" (`/api/auth/signup`) and "Sign in" (`/api/auth/login`) (legal links later); a visitor without a session lands there instead of being redirected to Entra. A sign-out button (profile menu): `POST /api/auth/logout`, then `location.assign(logoutUrl ?? '/sign-in')`; Entra returns to `/`, which shows `/sign-in` again. On `/sign-in?authError=` show a message next to the buttons. A session that expires during use still sends the user to `/api/auth/login?returnTo=<current path>`. Later, with BE-9.1x: "Delete account" in the profile page and a public deletion-request page for Google Play. Optionally pass `returnTo` with the current path. Handle `403 CSRF_REJECTED` (reload, then retry once). Generate the `Me` type from the snapshot. Local e2e needs no change. The test-stage e2e suite moves to GitHub Actions and signs in as the e2e user (§6) | After BE-9.06 merges |

## 8. Risks

| Risk | Mitigation |
|---|---|
| Two owners for one person (pairwise `sub`) | BFF-1 (`oid`), the issuer-equality guard, and the IT with the same `oid` but different `sub` |
| Login loop between SPA and provider | The callback never answers `401` (BFF-7); the frontend does not auto-redirect on `authError` or after sign-out |
| Client secret expires (180 days) and sign-in breaks | Logged `auth.sign-in.failed` with the provider code; rotation runbook (INF-9.7); the bearer path keeps working |
| Session rows from unauthenticated `/api/auth/login` and `/api/auth/signup` calls | 10-minute pre-login idle timeout and per-minute clean-up; Ingress rate limits on `/api/auth/**` (§7) |
| Bot or spam sign-ups (open sign-up) | Email verification and brute-force protection at Entra; Ingress rate limits; sign-up count monitored; paid fraud protection only if needed (§2.9) |
| Store rejection: no in-app account deletion | BFF-13: BE-9.1x is the last step before the first store submission |
| Deletion request before BE-9.1x exists (GDPR) | The owner deletes the Entra user and the owner's rows by hand (§2.9) |
| Test is public: anyone can sign up and create test data | Same controls as prod (email verification, rate limits); test data is disposable; a separate tenant |
| Automated sign-in breaks when Microsoft changes the hosted page, or smart lockout locks the e2e user | Selectors by accessible name in one sign-in step; one sign-in per run with no retries; e2e user and password only in the GitHub environment `test`; test tenant only |
| `prompt=create` not honoured by the tenant | Checked in BE-9.00; the fallback is the hosted page's "Create one" link (§2.9) |
| Session format changes on upgrade | Unreadable means signed out (`401`), never `500`; tested with a corrupted row |
| Same-site test subdomain | `__Host-` session cookie and header-only CSRF token (BFF-5) |
| Cookie-authenticated writes from a forged page | `SameSite=Lax` session cookie plus the CSRF header; JSON-only endpoints |

## 9. Gate 9.1 (public web sign-up, sign-in and sign-out)

On the test stage, a new user creates an account from `/sign-in` on Entra's branded pages without any admin step,
lands in onboarding, signs out, and signs in again to the same data. The browser holds only
`__Host-atlas-session` and `XSRF-TOKEN`, no token is in browser storage, and the session row holds only the ID token (no access or refresh token). `/me` returns the
display name. Writes without the CSRF header get `403`. Logout ends both the backend session and the Entra session.
The bearer path still works. Sessions survive a backend restart. `atlas` runs with `auth: true` against test, and its test-stage e2e suite runs in GitHub Actions as the e2e user, including the `/sign-in` page and sign-out (§6).
Every item in §5 is done with green CI. ADR-0005 and API-CONTRACT describe the delivered behaviour.

**Status 2026-12-29: met, except that a session survives a backend restart.** Sessions are rows in PostgreSQL
(Spring Session JDBC), so a restart should keep them, but nobody has checked this on test yet. Check: `kubectl -n atlas-test rollout restart deployment atlas-backend` while signed in, then reload: still signed in.

## 10. Rest of Phase 9 (planned when started)

| IDs | Item | Depends on |
|---|---|---|
| BE-9.10…9.19 | Account export and deletion (`/api/v1/account`, every table that exists then; deletion also ends sessions by `principal_name` and deletes the Entra user, BFF-13). **Last step before the first App Store and Google Play submission** (owner, 2026-12-23; §2.9), not part of the first working web version; decision §4.1 on the Phase 7/8 modules | This part |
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
- Microsoft Entra External ID, sign-up and sign-in user flows (email with password or one-time code; Google, Facebook,
  Apple federation): <https://learn.microsoft.com/en-us/entra/external-id/customers/how-to-user-flow-sign-up-sign-in-customers>;
  Microsoft Graph, delete user (permissions): <https://learn.microsoft.com/en-us/graph/api/user-delete>; External ID
  FAQ (50,000 free MAU) and security guidance (fraud protection integrations) (accessed 2026-12-23).
- App Store Review Guidelines 4.8 (login services) and 5.1.1(v) (account deletion):
  <https://developer.apple.com/app-store/review/guidelines/>; Google Play account deletion requirements:
  <https://support.google.com/googleplay/android-developer/answer/13327111> (accessed 2026-12-23).
- Microsoft identity platform, ID token and access token claims (`sub` pairwise, `oid` stable):
  <https://learn.microsoft.com/en-us/entra/identity-platform/id-token-claims-reference>,
  <https://learn.microsoft.com/en-us/entra/identity-platform/access-token-claims-reference> (accessed 2026-12-23).
- OWASP ASVS 4.0.3 V3.3 (session timeout); RFC 9700; IETF draft OAuth 2.0 for Browser-Based Applications (BFF).
