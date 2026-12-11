# Commerce Lab — Cards

Single source of truth for what's done and what's next. Lives in the repo, updated at the end of every session.

## Rules
- Card IDs follow `ROADMAP.md` (the 30-day sprint, Dec 5 → Jan 3; full speed from Day 7, Dec 11, after the Dec 11 revision). Cut cards live in `docs/ROADMAP-full.md`.
- One card in **Now** at a time.
- A card = question → prediction → experiment → result → lab note (`docs/labs/NN-name.md`). Sprint mode: extra rounds only when a result surprises. Generated or simplified cards: Result + Interview version only.
- New technology only enters when a card needs it. No card, no Kafka.
- End every session by updating the **Parking note**, even after a short day.
- Missed days: resume from the parking note. Drop a *theory* or optional item, never M5-02, M5-03, M5-05 or M5-06.

## Now
- [ ] **M2-04 Validation + `ProblemDetail` errors** (generate) — replace the `ResponseStatusException`s in cart and order code with a `@RestControllerAdvice`; map `OutOfStockException` (with the product id) and bean validation to `ProblemDetail`.

## Next — M2 + Foundations (Days 7–11, Dec 11–15)
- M2-05 `Idempotency-Key` (hand-written, keep), M2-06 `GET /orders` + N+1 (short).
- Foundations (generate): X1 CI (GitHub Actions), X2 OpenAPI/springdoc, X3 Actuator + metrics + trace IDs in logs, X4 virtual threads on, X5 README v1 (by Dec 16). Make the GitHub repo public or shareable before applying.
- M1 exit check (mock interview) is deferred, to be picked up later.

## Later (pull cards from `ROADMAP.md` when the previous module's exit check passes)
- **M5** Days 12–20 (Dec 16–24) — Ollama embeddings + DeepSeek chat, user-scoped tools, policy RAG, eval suite (12–15 cases), guardrails, cost/latency metrics, timeout fallback, MCP server, React chat page. M5-04 hybrid search skipped.
- **M4** Days 21–23 (Dec 25–27) — outbox, Kafka, shipment consumer, idempotent consumer, DLT config; optional SSE order status to React. Dual-write explained in README, not reproduced.
- **M3** Days 24–25 (Dec 28–29, with M6-01) — payment states, fake provider, split transactions, Resilience4j config, compensation.
- **M6/M7** Days 25–26 (Dec 29–30) — `@Cacheable` catalog cache, Dockerfile + full compose + final README; optional k6 run.
- **Interview mode** Days 27–30 (Dec 31–Jan 3) — mocks, HLD, 1 LLD run, 5 STAR stories, Angular + React refresh, resume + portfolio.

## Done
- [x] **C00 Skeleton** — Gradle, Java 25, Boot 4, Flyway V1 product seed, Testcontainers smoke test. (2026-10-27)
- [x] **M1-01 Oversell** — naive read-modify-write under 100 concurrent requests, stock 10; 79–83 units oversold. → `docs/labs/01-oversell.md` (2026-11-10)
- [x] **M1-03 Optimistic locking** — `@Version` + retry; 0 oversold on all runs, lost sales without retry. → `docs/labs/02-fixing-oversell.md` step 1 (2026-11-10)
- [x] **M1-04 Pessimistic locking** — `SELECT ... FOR UPDATE`; 10 sold, 0 conflicts, honest "out of stock". Deadlock explained by reasoning only (test dropped as too complex, not observed). → `docs/labs/02-fixing-oversell.md` step 2 (2026-11-11)
- [x] **M1-02 Atomic conditional update** — `UPDATE ... WHERE id = ? AND stock >= ?`, check rows affected. 10 sold, 0 oversold, 90 honest "out of stock", no retry or lock. Speed vs pessimistic inconclusive (one round, warm-up), prediction 4 not supported. → `docs/labs/02-fixing-oversell.md` step 3 (2026-11-24)
- [x] **M1-05 Isolation levels** — naive read-modify-write at all four levels, no retry, `@Version` off for the run. Read Uncommitted = Read Committed: oversold 9 (10 threads) and 62–75 (100 threads). Repeatable Read and Serializable: 0 oversold, identical for one row; 1 of 10 sold at 10 threads, 10 of 10 at 100 threads with 34–36 conflicts. `40001` surfaces as `CannotAcquireLockException`. Retry not run (sprint cut). → `docs/labs/03-isolation-levels.md` (2026-12-07)
- [x] **M1-06 @Transactional traps** — five traps plus two controls in `TransactionalTrapsTest`, 10 tests. Self-invocation and private: no transaction, row stays (autocommit). Package-private: transactional. Checked exception commits unless `rollbackFor`. `REQUIRES_NEW` on another bean: audit survives the outer rollback (different transaction ids); on the same bean it is ignored. Swallowed inner `REQUIRED` exception: `UnexpectedRollbackException`, everything rolled back. Trap code and lab note written by Claude Code on request, not by hand. → `docs/labs/04-transactional-traps.md` (2026-12-07)
- [x] **M1-07 Compare all approaches + ADR** — comparison table of seven approaches from the Lab 01–03 numbers (timings left out) plus ADR-001: atomic conditional update for the stock counter, Read Committed kept. Drafted by Claude Code on request; Interview version not yet said out loud, mock interview deferred. → `docs/labs/05-comparison-adr.md` (2026-12-10)
- [x] **M2-01 Users + Spring Security + JWT** — Keycloak 26.4 in compose (seeded realm, alice USER / admin ADMIN), resource server with `issuer-uri` and a realm-roles converter, `/me` and `/admin/ping`; setup generated by Claude Code. Cases 1–7 traced with TRACE logs: bad token stops at `BearerTokenAuthenticationFilter`, no token or wrong role stops at `AuthorizationFilter`, `ExceptionTranslationFilter` picks 401 vs 403. JWKS fetched lazily on the first token, not at startup; Spring Security 7 adds `FACTOR_BEARER`. Expired/refresh tokens, Keycloak down, logout and the default converter skipped. Lab note trimmed to a "Remember" summary on request (predictions removed; full version in `63b1b6a`); Interview version written by Claude Code, not yet said out loud. → `docs/labs/06-security-filter-chain.md` (2026-12-10)
- [x] **M2-02 Product & cart CRUD** (generated, simplified, no lab note) — `GET /products` (paged, max 50), `GET /products/{id}`, `POST`/`PUT /admin/products` (PUT changes name and price only); `GET /cart`, `PUT`/`DELETE /cart/items/{productId}`. `V2__cart.sql`: `cart` (unique `owner_sub`) + `cart_item` (unique `cart_id, product_id`). Owner = JWT `sub`; cart created with HQL `insert ... on conflict do nothing`, quantity set with HQL upsert; delete is JPQL scoped to the owner's cart. 400 / 404 / 409 (advisory stock check) before any write. **Result:** 29 tests green; `GET /cart` with 3 items runs 1 items query + 3 product selects (N+1 baseline for M2-06). **Interview version** (written by Claude Code on request, not yet said out loud): "The cart owner always comes from the verified JWT's `sub`, never from a path or body, so nobody can reach another user's cart by editing a request, and `sub` stays stable when a username changes. Setting a quantity is one upsert on the unique `(cart_id, product_id)`, and the cart itself is created with insert-on-conflict-do-nothing, so a repeated PUT or two racing first requests still leave one cart and one row, with no read-then-write gap. The cart stores only product id and quantity: the price is snapshotted into the order at checkout, and the stock check on add is only advisory, because the real guarantee is the atomic conditional UPDATE when the order is placed. Reads are read-only transactions returning DTOs, and `GET /cart` keeps plain lazy loading on purpose as the baseline for the N+1 card." (2026-12-11) **Revision follow-up (2026-12-11):** V1 and V2 switched to `BIGINT GENERATED ALWAYS AS IDENTITY` and `TEXT` (V1 edited in place, local database reset); reminders in `docs/notes/postgres-types.md` (identity vs `BIGSERIAL`, `TEXT` vs `VARCHAR`, `TIMESTAMPTZ` vs `TIMESTAMP`). Discussed: `ON DELETE CASCADE` vs the default on `product_id`, unmapped `created_at` (recommendation for M2-03: `TIMESTAMPTZ DEFAULT now()` + `@CreationTimestamp Instant`, no auditing yet), lazy `@ManyToOne`. Schema from memory and the flows/race conditions revised by hand on a whiteboard (not reviewed here).
- [x] **M2-03 `POST /orders` from cart** — `placeOrder` written by hand (three review rounds): one transaction; lock the caller's `cart` row (`@Lock(PESSIMISTIC_WRITE)`, sent as `FOR NO KEY UPDATE`); read items, sort by product id, `InventoryService.placeOrderAtomic` per item (joins the transaction); out of stock, missing or empty cart → 409; lines snapshot name and price; delete only the ordered cart item ids. Generated: `V3__orders.sql`, `Order`/`OrderLine` (lines cascaded, `productId` plain column + FK), sealed `OrderStatus` + converter, `createdAt` as `Instant` from the DB clock, record DTOs, controller, tests. **Result:** 37 tests green (`OrderApiTest` 6, `OrderConcurrencyTest` 2). Removal check: without the sort 20/20 rounds deadlocked (`40P01`); without the cart lock 20/20 rounds placed 2 orders (stock 6 instead of 8). Known gaps: quantity change from a 2nd tab mid-checkout, price read before the row lock, N+1. Mock interview done (feedback: name the problem before the fix, quote the numbers, the atomic update doesn't stop a double submit). Interview version and answer sheet written by Claude Code on request, not yet said out loud. → `docs/labs/07-place-order.md` (2026-12-11)

## Parking note
**Session 2026-12-11 (Day 7), M2-03:** closed. Lab 07 has the four concept sections asked for (sealed `OrderStatus` + converter, `Instant` vs `LocalDateTime`, why `Order` owns its lines but `Cart` doesn't, why `OrderLine.productId` is a plain id), the Result with the removal check, an answer sheet (map, flow, risks, limits) and the Interview version. **New working agreement:** close each card with a mock interview (answers out loud) and a one-page answer sheet; answer open questions as Map → Flow → Risks → Limits and focused ones as Problem → Break → Fix → Proof → Trade-off. **To do:** say the Interview version and the open-question answer out loud from the sheet headings; recall the four risks without notes in 2–3 days; add the four M2-03 risks to the Notion Q&A Bank. Lab 02 step 2 says `SELECT ... FOR UPDATE`, but `PESSIMISTIC_WRITE` is sent as `FOR NO KEY UPDATE` on Postgres (seen in M2-03); worth a one-line correction there.

**Plan revised 2026-12-11 (Day 7):** on the bench, so full speed (~7.5 h/day) from today. `ROADMAP.md` now tags every card keep / simplify / skip; build should finish by about Dec 30. **Priorities:** P0 = Interview Q&A prep doc (2.5 h/day; internal interviews can come any time), P1 = this project (3 h/day); on an interview day the build block is skipped. Added: Foundations X1–X5 (CI, OpenAPI, observability, virtual threads, README), modern Java in new code (records, sealed states, pattern matching), React chat page replacing the Angular one (M5-10), optional SSE order status (M4-07) and k6 run. M2-02 committed (`740192d`) and closed 2026-12-11; M2-03 closed 2026-12-11 (not yet committed when closed); M2-04 is in Now. Applying to Java backend roles from Dec 11; AI-flavoured roles after M5-05 (~Dec 20).

Session 2026-12-10 (Day 6 of the sprint; ramp-up, 2–3 h/day). **About two days behind plan:** M1 was planned for Days 1–4 and M2 for Days 5–10. The roadmap's fallback applies: M2 may slip into Day 11.

**Done today:** M1-07 was drafted by Claude Code on request (not by hand): `docs/labs/05-comparison-adr.md` with the comparison table (seven approaches, numbers from Labs 01–03, timings left out) and ADR-001 (Architecture Decision Record). Decision: atomic conditional update for the stock counter, Read Committed kept, `@Version` kept for other write paths. The ADR commits M2-03 to one atomic UPDATE per item in one transaction, items in ascending product id order, whole order rolled back on any 0 rows. The revision block and the mock interview were skipped today.

**M1-07 closed on request** without the Interview version said out loud; the mock interview (M1 exit check) is deferred. Still worth doing: check the three points in Lab 05 (deadlock cells are reasoned, not measured; "about half the attempts wasted" comes from the 10-thread runs only; agree with the M2-03 design in the ADR). M2-01 is in Now; steps are being discussed first, nothing added yet.

**Plan for the next session (Day 7, about 2–3 h):**
2. M1 exit check: mock interview with Claude as interviewer (~30 min), starting with "How do you prevent overselling?", follow-ups and one unseen scenario. Not yet added to `ROADMAP.md`. Afterwards tighten the thin Q&A Bank answers.
3. Start M2-01 (Security + JWT): Claude generates the config, I trace the filter chain for one request.
4. If there is time: the skipped revision (rewrite M1-06 trap 1 and its control from a blank file).

**Working agreements:** theory first, in plain language with diagrams, before any predictions. I write the service-side method and say what the test must prove; Claude writes fiddly harness plumbing. DSA is tracked in Notion, not here.

**Git:** everything is committed and pushed, including Lab 05 and the M1-07 close (2026-12-10). Two small things are left for me inside Prediction sections: Lab 03's "Predictions" is plain text and should be a `## Prediction` heading, and Lab 04 trap 3 still has an unanswered `rollbackFor` scaffold prompt. Lab 05 has no Prediction section (no experiment).

**State to know:** `@Version` is on `Product`. In `OversellTest` only the two atomic rows are active. The eight isolation rows are commented out and need `@Version` off to reproduce the M1-05 numbers. The optimistic and pessimistic rows are also commented out.

**Open items:** M1-06 did not measure the two connections held during `REQUIRES_NEW` (needs `pg_backend_pid()`; pool exhaustion is M3), and its private-method test cannot be told apart from self-invocation. M1-02 speed comparison stays inconclusive (one round, warm-up; the multi-round run was cut from M1-07); the `clearAutomatically` stale-read effect is reasoned, not tested; retry on `40001` not run (cut); nothing proves the Serializable setting is applied (one row cannot tell it from Repeatable Read); review nits left: three copied retry loops in `RetryingOrderPlacer`, its stale Javadoc, no quantity check in `readCheckAndDecrement` or `placeOrder`. Study notes are in Notion under Commerce Platform (isolation levels note, merged 2026-12-07; `@Transactional` traps note, updated with the lab results 2026-12-07). The Interview Q&A Bank has eleven M1 entries: ten are filled in (the M1-05 and M1-06 ones on 2026-12-07) and all ten are at "Can explain"; the flash-sale design entry is a placeholder until Interview mode. A saved view filtered to Module = M1 would make quick revision easier and has not been created.

---

## Lab note template (`docs/labs/NN-name.md`)
```
# NN — Title
## Question
## Prediction (written before running)
## Experiment
## Result (numbers)
## Why
## Options & trade-offs      (only when choosing between approaches)
## Decision                  (only when choosing between approaches)
## Interview version (3–4 sentences)   ← required, every card
```
