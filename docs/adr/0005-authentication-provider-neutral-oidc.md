# ADR-0005: Authentication: provider-neutral OIDC, BFF session for web, PKCE system browser for Capacitor

- Status: Accepted (2026-11-27, owner review BE-2.2; provider Microsoft Entra External ID accepted 2026-11-12).
  Amended 2026-12-01 (stages), 2026-12-23 (public sign-up) and 2026-12-28 (web sign-in as built in Phase 9,
  BFF-1…BFF-13; see [Amendment 2026-12-28](#amendment-2026-12-28-web-sign-in-as-built-phase-9-part-1))
- Date: 2026-11-12
- Deciders: @hsnrzv (owner); proposed by the backend planning agent

## Context

Atlas stores personal, financial, health-related and relationship data (`project-instruction.md` §13).
Authentication must be in place before any publicly reachable deployment. §13.1 requires:

- OIDC/OAuth2 instead of our own password storage.
- Authorization Code + PKCE for public/native clients, and preferably a BFF/session for the web.
- Validation of issuer, audience, signature, expiry and scopes.
- Owner-level authorization on every query.
- HttpOnly secure cookies with CSRF protection.
- A system-browser login for Capacitor, with tokens in secure native storage.
- No test identity in production.

The identity provider (§21.1) was decided by the owner on 2026-11-12: Microsoft Entra External ID (see the
provider choice below). The mobile auth/storage plugins (§21.9) are open. Phase 3 must enforce ownership; Phase 9
integrates the provider. The edge contract routes only `/api/` to the backend and
everything else to the frontend.

Verified on 2026-11-12: Spring Boot 4.1.2 manages Spring Security 7.1.2 and Spring Session 4.1.1.
Spring Security, not included in Phase 1, provides an OAuth2 resource server (JWT) and an OAuth2 client
(login).

## Decision

Proposed default:

1. **Provider-neutral Spring Security configuration.** Only standard OIDC discovery and JWKS are used.
   Provider-specific values (issuer URI, client ID/secret, audience) come from environment variables and
   secrets, never from code. No provider SDK is used.
2. **Resource server for `/api/**`** (`spring-boot-starter-security-oauth2-resource-server`; Boot 4
   deprecates the old `spring-boot-starter-oauth2-resource-server` name).
   - Every request is authenticated, except `/actuator/health/**` and `/actuator/info`.
   - JWT access tokens are validated for signature (JWKS), issuer, expiry/not-before, and a mandatory
     audience (`spring.security.oauth2.resourceserver.jwt.audiences`; spike BE-2.3 confirmed that this
     Boot property rejects a wrong `aud` with `401`, so no custom validator is needed). Boot skips the
     audience check when the property is empty, so start-up fails if a token provider is configured without
     an audience, or if neither a provider nor the `local` identity is configured (`ResourceServerGuard`,
     BE-4.5). Required scopes are checked per endpoint family.
   - Spike findings for Phase 3 (BE-3.03; `docs/implementation/phase-2-contract-review.md` §4, S-6…S-8):
     with the starter on the classpath the context does not start without a configured `JwtDecoder`, so
     tests and the `local` identity (B-2) must be configured first. Spring Security 7 answers `401` with an
     empty body and `WWW-Authenticate: Bearer resource_metadata=…` (RFC 9728); an entry point and an
     access-denied handler return Problem Details (`UNAUTHENTICATED`, `FORBIDDEN`) instead.
3. **Web uses a BFF session.** The backend acts as a confidential OAuth2 client
   (`spring-boot-starter-security-oauth2-client`, Authorization Code + PKCE):
   - Tokens stay on the server. (Amended 2026-12-28: the server keeps only the ID token, for logout; no access or
     refresh token, BFF-2.)
   - The browser receives only a `__Host-` prefixed `Secure; HttpOnly; SameSite=Lax` session cookie.
   - Sessions are stored in PostgreSQL via Spring Session JDBC, so they survive restarts and rolling
     updates.
   - CSRF protection is on: cookie-to-header token for the Angular `HttpClient` XSRF support. (Amended
     2026-12-28: the token is accepted only from the header, never from a form parameter, BFF-5.)
   - Login/callback/logout endpoints are mapped under `/api/auth/**` so the existing edge routing works
     unchanged.
4. **Native (Capacitor) uses Authorization Code + PKCE in the system browser** (RFC 8252) as a public
   client, with a claimed HTTPS redirect (or app-specific scheme if not possible).
   - Tokens are stored only in OS secure storage (Keychain / Android Keystore-backed) and sent as
     `Authorization: Bearer` to the resource server.
   - The `atlas` repository owns the plugin choice (to verify for Capacitor 8 compatibility).
5. **One owner model for both channels.** The authenticated principal (`iss`, `sub`) is mapped to an
   internal `owner_id` UUID (`profile_app_user`, created on first login). (Amended 2026-12-28: `iss` plus a
   configurable subject claim, `oid` on Entra, because Entra's `sub` differs per application, BFF-1.) Application services take the
   owner from a `CurrentOwner` abstraction in `shared`, never from request bodies or paths. Every
   repository query is owner-scoped. Cross-owner access returns `404` (no existence leak).
6. **Tests and local development.**
   - Tests use `spring-security-test` JWT/OIDC request post-processors.
   - Local full-stack development uses Keycloak from `atlas-infra/local` when needed (open, see below).
   - A test/dev identity, if introduced, is only active in profiles `local`/test. The application fails
     to start if it is enabled together with `dev`, `staging` or `prod`. (Amended 2026-12-01: the stages are
     now `local`, `test` and `prod`; the guard refuses `test`, `prod` and the retired `dev`/`staging`.)
7. **Phasing.** Phase 3 adds the resource server, owner mapping and owner checks (Phase 3 exit
   criterion). The BFF login flow and the production provider follow in Phase 9, or earlier if any
   environment becomes reachable from the internet.

Provider choice (§21.1). Options as compared before the decision:

| Option | Pros | Cons |
|---|---|---|
| Managed OIDC (e.g. Microsoft Entra External ID, Auth0, other OIDC-certified SaaS) | No identity server to patch, back up or monitor; MFA/passkeys/brute-force protection included; fits a one-person operation | Vendor terms, free-tier limits and pricing to verify; data residency to check; less control over login UI |
| Self-hosted Keycloak | Full control, open source (Apache-2.0), same server locally and in production | Another stateful workload with its own database, upgrades, backups and security patching; extra compute cost on a small cluster (§13.1 warns about this) |

Recommended default: **managed OIDC provider for dev/staging/prod**, and Keycloak only as an optional local
test IdP, so that operating effort stays low.

**Owner decision (2026-11-12): Microsoft Entra External ID** (external tenant linked to the Azure subscription;
`atlas-infra` ADR-0009). Facts checked on 2026-11-12:

- The first 50,000 monthly active users are free. The SMS authentication factor is a paid add-on and is not used.
- Azure AD B2C is no longer available to new customers since 2025-05-01, so it is not an option.
- Authority: `https://<tenant-subdomain>.ciamlogin.com/`. A custom sign-in domain needs Azure Front Door, which is
  out of MVP scope.
- Authorization Code + PKCE for public native clients and confidential web clients are supported.
- ~~Self-service sign-up is disabled in the user flow (`isSignUpAllowed: false`); the owner account is created by an
  admin (B-8).~~ **Amended 2026-12-23 (owner):** Atlas is published on the web, the App Store and Google Play, so
  self-service sign-up is **enabled**. Sign-up, sign-in and password reset use Entra's Microsoft-hosted,
  Atlas-branded user-flow pages. The web enters them through the BFF (`/api/auth/login`, `/api/auth/signup`) and the
  native apps through the system browser. Email with password, no social login at launch. In-app account deletion
  also deletes the Entra user (B-8 revised;
  [phase-9/bff-session.md](../implementation/phase-9/bff-session.md) §2.9, decisions BFF-11…BFF-13).

This decision does not change the provider-neutral design above. Issuer, client IDs, audience and secrets remain
configuration. No Microsoft SDK is added to the backend.

## Consequences

- The backend has two authentication entry points (session cookie, bearer token) that must both resolve
  to the same owner. Security tests must cover unauthenticated access, wrong audience/issuer, expired
  tokens, CSRF, and cross-owner access for both channels (§17.2).
- The BFF makes the backend stateful (sessions). Spring Session JDBC keeps it compatible with several
  replicas but adds a `spring_session` table set, which is created by Flyway, not by Spring Session's
  auto-initialiser.
- Same-origin hosting (edge routes `/api/` and `/` on one host) is required for the cookie model. This
  matches the local edge and the planned Kubernetes ingress.
- Changing the identity provider later is a configuration change plus a subject-mapping migration
  (`profile_app_user` keeps `issuer` + `subject`; `subject` holds the configured subject claim since Phase 9).

## Amendment 2026-12-28: web sign-in as built (Phase 9, part 1)

The owner decided BFF-11…BFF-13 on 2026-12-23 and approved BFF-1…BFF-10 with the recommended defaults on
2026-12-24 ([phase-9/bff-session.md](../implementation/phase-9/bff-session.md) §4). The code was merged on 2026-12-25
(PR #46) and runs on the test stage since 2026-12-27. Decisions 3 and 5 above now read as follows; the rest is
unchanged.

| ID | Decision as built |
|---|---|
| BFF-1 | **Owner key:** `iss` plus the claim named by `atlas.security.subject-claim` (default `sub`, `oid` on test and prod). Entra issues a pairwise `sub` per application, so web (ID token of the web client) and native (access token for the API) would otherwise map to two owners; `oid` is the same in every application of the tenant. A token or ID token without the claim gets `401`, or `authError=sign_in_failed` at the callback. `profile_app_user.subject` keeps its column. The client's issuer must equal the resource server's issuer (start-up guard), so both channels produce the same `iss` |
| BFF-2 | **Tokens kept:** only the ID token in the session, for logout. Scopes `openid profile`; no `offline_access`, no API scope; authorized clients go to a no-op repository, because the backend calls no API on the user's behalf |
| BFF-3 | **Session lifetime:** idle 30 minutes (`spring.session.timeout`), absolute 12 hours (`atlas.security.session.absolute-timeout`; OWASP ASVS L2) |
| BFF-4 | **Session format:** Spring Session JDBC on Flyway migration V120 (`spring_session`, `spring_session_attributes`); attributes as `jsonb` through Spring Security's Jackson modules with an allow-list of types. A row that cannot be read means "signed out" (`401`), never `500` |
| BFF-5 | **CSRF:** cookie `XSRF-TOKEN` (readable by JavaScript, `SameSite=Lax`), token only from the `X-XSRF-TOKEN` header, never from a `_csrf` parameter, which closes cookie tossing from a sibling subdomain. A rejected token gives `403 CSRF_REJECTED` (`401` when nobody is signed in). Exempt: the bearer chain, and the local `X-Atlas-Dev-User` header while the development identity is on |
| BFF-6 | **Logout:** `POST /api/auth/logout` ends the session and answers `200 {"logoutUrl": …}`; the SPA navigates to Entra's `end_session_endpoint` (with `id_token_hint`, `client_id`, `post_logout_redirect_uri`, and `logout_hint` from the optional `login_hint` claim so Entra skips its account picker). A `302` would fail under `fetch` and the CSP `connect-src 'self'` |
| BFF-7 | **Sign-in failure:** `302 /sign-in?authError=access_denied\|sign_in_failed`, never `401`, so the SPA cannot loop |
| BFF-8 | **OpenAPI:** `/api/auth/**` is excluded (navigation endpoints), documented in API-CONTRACT §9.0; `GET /api/v1/me` is included |
| BFF-9 | **Pre-login sessions:** a started sign-in lives in a session with a 10-minute idle timeout |
| BFF-10 | **Required client:** `prod` refuses to start without the web client; `test` starts without it, with web sign-in off |
| BFF-11 | **Public sign-up:** enabled in the Entra user flow, on Microsoft-hosted, Atlas-branded pages; `GET /api/auth/signup` adds `prompt=create` (confirmed on the test tenant 2026-12-28) |
| BFF-12 | **Sign-in methods at launch:** email with password, with self-service password reset; no social login |
| BFF-13 | **Account deletion:** in the app and through a web link, deleting Atlas data, sessions and the Entra user; the last step before the first store submission (Phase 9, BE-9.1x) |

How the two entry points are separated: a request to `/api/**` (except `/api/auth/**`) with an `Authorization`
header goes to a stateless bearer chain without CSRF, which ignores a session cookie. Every other request goes to
the browser chain (session cookie `__Host-atlas-session`, `HttpOnly; Secure; SameSite=Lax; Path=/`, or the
development identity in `local`). Sign-in starts at `GET /api/auth/login` or `/api/auth/signup`, uses Authorization
Code with PKCE (S256, added explicitly because Spring Security applies PKCE by itself only to public clients) and
returns through `/api/auth/login/oauth2/code/oidc`. `GET /api/v1/me` returns the display name from the session or
token. Further start-up guards: only the registration `oidc`; the development identity and a client never together;
the `__Host-` cookie must be `Secure`, `Path=/` and without a domain. Sign-in, failure, sign-out and expiry are
logged as security events without tokens, codes or personal data.

Consequences of the amendment:

- Web and native sign-ins of one person share one owner, as long as both use the same tenant and the subject claim
  stays `oid`. Changing the claim later is a subject-mapping migration.
- For app-only tokens (the test client `atlas-e2e-test`) `oid` is the service principal's object ID; if it differed
  from the old `sub`, the e2e owner on test is created again (test data only).
- The backend now holds a client secret (180 days, Key Vault, rotated by `atlas-infra`). An expired secret shows up
  as `auth.sign-in.failed` with `AADSTS7000222`.
- Local development keeps the development identity; no local IdP is set up. A local IdP would need HTTPS for the
  `__Host-` cookie.

## Alternatives considered

- **SPA as public OAuth client with tokens in the browser:** simpler backend, but tokens in browser
  storage are exposed to XSS, and the IETF browser-based apps guidance prefers a BFF. The spec also
  prefers a BFF.
- **Separate BFF gateway (e.g. Spring Cloud Gateway, oauth2-proxy):** keeps the API stateless, but adds
  another deployable and configuration for one user. Can be reconsidered if more clients appear.
- **Own username/password storage:** explicitly forbidden by §13.1.
- **Embedded WebView login on mobile:** insecure and against RFC 8252; providers often block it.

## References

- `project-instruction.md` §13.1, §13.2, §17.2, §18 (Phases 3 and 9), §21.1, §21.9
- Spring Security, OAuth2 resource server JWT:
  <https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html>
  (accessed 2026-11-12)
- RFC 8252, OAuth 2.0 for Native Apps: <https://datatracker.ietf.org/doc/html/rfc8252>
- RFC 9700, Best Current Practice for OAuth 2.0 Security: <https://datatracker.ietf.org/doc/html/rfc9700>
- IETF draft, OAuth 2.0 for Browser-Based Applications:
  <https://datatracker.ietf.org/doc/draft-ietf-oauth-browser-based-apps/> (accessed 2026-11-12)
- Phase 9 part 1 plan and findings: [phase-9/bff-session.md](../implementation/phase-9/bff-session.md)
- ADR-0004 (owner FK), ADR-0006 (error format); see `atlas-infra` PLAN-INFRASTRUCTURE-CICD (secrets,
  ingress), `atlas-infra` ADR-0009 (Azure services) and the `atlas` PLAN-FRONTEND (Capacitor auth plugin)
- Microsoft Entra External ID overview:
  <https://learn.microsoft.com/en-us/entra/external-id/customers/overview-customers-ciam> (accessed 2026-11-12)
- Microsoft Entra External ID pricing:
  <https://learn.microsoft.com/en-us/entra/external-id/external-identities-pricing> (accessed 2026-11-12)
