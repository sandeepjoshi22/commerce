# 06 — Spring Security filter chain with Keycloak JWTs

## Question
How does Spring Security turn a request with a Keycloak JWT into 200, 401 or 403, and when does the app talk to Keycloak?

## Remember
**The four filters that matter** (of 13, in order):

| #  | Filter                             | Job                                                                 |
|----|------------------------------------|---------------------------------------------------------------------|
| 7  | `BearerTokenAuthenticationFilter`  | Who are you? Checks signature + expiry locally. Bad token → 401 here, chain stops. |
| 10 | `AnonymousAuthenticationFilter`    | No token is not an error: marks the request `anonymousUser`.       |
| 12 | `ExceptionTranslationFilter`       | Wraps 13. Refused + anonymous → **401**; refused + logged in → **403**. |
| 13 | `AuthorizationFilter`              | Are you allowed? Checks the URL rules (`hasRole("ADMIN")`).        |

**What each case looks like**

| Request                         | Status | Stopped by | `WWW-Authenticate`   |
|---------------------------------|--------|------------|----------------------|
| no token (any path, even admin) | 401    | 13 → 12    | `Bearer`             |
| bad signature / garbage token   | 401    | 7          | `invalid_token`      |
| valid token, missing role       | 403    | 13 → 12    | `insufficient_scope` |
| valid token, right role         | 200    | —          | none                 |

**Keycloak traffic:** none at startup. With `issuer-uri`, the first request carrying a token fetches
`.well-known/openid-configuration` and the JWKS (public keys), then caches them. Every token after that is verified locally.

**Roles:** Keycloak puts roles in `realm_access.roles`; Spring doesn't read that by default, so a converter maps them to `ROLE_*`.
Spring Security 7 also adds `FACTOR_BEARER` (how the user logged in), so alice has `ROLE_USER, FACTOR_BEARER`.

**Stateless:** no session, no `JSESSIONID`, CSRF off (no cookie for a forged request to use).

**Surprised me:** I expected a JWKS call at startup; it's lazy.

Not tested: expired and refresh tokens, Keycloak down, logout, refresh rotation, the default converter.

## Interview version (3–4 sentences)
The app verifies the Keycloak JWT locally: `BearerTokenAuthenticationFilter` checks the signature against Keycloak's public keys (fetched once from the JWKS endpoint and cached) and the expiry, and rejects a forged, garbage or expired token with 401 straight away. With no token the request continues as anonymous, and `AuthorizationFilter` at the end of the chain decides whether this user may call this URL, using roles our converter maps from `realm_access.roles` to `ROLE_*`. If it refuses, `ExceptionTranslationFilter` turns that into 401 for an anonymous user and 403 for a logged-in user without the role. Keycloak is only contacted for the keys, lazily on the first token, so the app is stateless: no session, no per-request call to the identity provider.
