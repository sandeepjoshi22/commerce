# 06 — Spring Security filter chain with Keycloak JWTs

## Question
How does Spring Security decide whether a request carrying a Keycloak JWT gets
200, 401 or 403, which filter makes that decision, and when does the app talk to Keycloak?

Ans: app gets jwt in auth header, this jwt is verfied locally. 200: if jwt is valid, not expired; 401: jwt missing for an endpoint that is protected; 403 if roles doesnt allow a user to access a particlar resource/url

## Prediction (written before running)

Setup: `GET /me` needs any logged-in user. `GET /admin/ping` needs role ADMIN.
alice has role USER, admin has role ADMIN. Access tokens live 5 min.

### A. Request outcomes
For each: status code · which filter decides · does the controller run? · any `WWW-Authenticate` header?

| #  | Request                                                                                  | Status | Deciding filter | Controller runs? | WWW-Authenticate? |
|----|------------------------------------------------------------------------------------------|--------|-----------------|------------------|-------------------|
| 1  | `GET /me`, no Authorization header                                                       | 401    | no idea         | no               | yes               |
| 2  | `GET /me`, alice's valid token                                                           | 200    | no idea         | yes              | no                |
| 3  | `GET /admin/ping`, alice's valid token                                                   | 403    | no idea         | no               | yes               |
| 4  | `GET /admin/ping`, admin's valid token                                                   | 200    | no idea         | yes              | no                |
| 5  | `GET /admin/ping`, no header                                                             | 401    | no idea         | no               | yes               |
| 6  | `GET /me`, alice's token with the payload edited (`USER` → `ADMIN`), signature unchanged | 401    | no idea         | no               | yes               |
| 7  | `GET /me`, `Bearer abc123` (garbage)                                                     | 401    | no idea         | no               | yes               |
| 8  | `GET /me`, alice's token expired 2 minutes ago                                           | 401    | no idea         | no               | yes               |
| 9  | `GET /me`, alice's token expired 30 seconds ago                                          | 401    | no idea         | no               | yes               |
| 10 | `GET /me`, alice's **refresh** token sent as the bearer token                            | 401    | no idea         | no               | yes               |

### B. Talking to Keycloak
11. Keycloak is stopped and the app starts. Does the app boot? What does the first `GET /me` with a valid token return? Ans: no idea
12. Keycloak is running. The app handles 100 requests with valid tokens. Roughly how many HTTP calls does the app make to Keycloak, and to which URL(s)? Ans: only one during app startup to jwks url
13. After those 100 requests, Keycloak is stopped. Does alice's still-valid token keep working? Does getting a new token work? ans: yes already issued non-expired jwts still work; new token fetching wont wok since keycloak is offline

### C. Refresh and logout
14. alice logs out in Keycloak. Does her current access token still work on `/me`? Does her refresh token still work? ans: access token will work util it expires, refresh token wont
15. alice refreshes with R1 and gets R2. Then she uses R1 again (Keycloak defaults). Does it work?ans: no idea, but i guess it shouldnt work with R1 since R2 is now issued

### D. Roles → authorities
16. With **no** custom converter, what authorities does admin's token produce, and what does `GET /admin/ping` return for admin? ans: 403 will return due to roles not matching due to different location for roles in keyclock; cannot recall the exact authorities sturcuture
17. With our converter (realm roles only, not merged), list alice's authorities exactly as Spring will see them.ans: cannot recall from memory

### E. The chain itself
18. Write down the filters you expect for a stateless resource server, in order. Mark which one stops the request in cases 1, 3 and 6. ans: cannot recall
19. Will any response include a `Set-Cookie: JSESSIONID=...` header? Why? ans: no, it is set only for session based login, ours is stateless