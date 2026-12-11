# Commerce Lab — Cards

Single source of truth for what's done and what's next. Updated at the end of every session.

## Rules
- Card IDs follow `ROADMAP.md` (30-day sprint, Dec 5 → Jan 3). Cut cards live in `docs/ROADMAP-full.md`.
- One card in **Now** at a time. New technology only enters when a card needs it.
- A card = question → prediction → experiment → result → lab note (`docs/labs/NN-name.md`). Extra rounds only when a result surprises. Generated or simplified cards: Result + Interview version only.
- Close a card with a mock interview (answers out loud) and an answer sheet in the lab note.
- End every session by updating the **Parking note**. Missed days: resume from it; drop a *theory* or optional item, never M5-02, M5-03, M5-05 or M5-06.

## Now
- [ ] **M2-04 Validation + `ProblemDetail` errors** (generate) — replace the `ResponseStatusException`s in cart and order code with a `@RestControllerAdvice`; map `OutOfStockException` (with the product id) and bean validation to `ProblemDetail`.

## Next — M2 + Foundations (Dec 11–15)
- M2-05 `Idempotency-Key` (hand-written, keep), M2-06 `GET /orders` + N+1 (short).
- Foundations (generate): X1 CI, X2 OpenAPI, X3 Actuator + metrics + trace IDs, X4 virtual threads, X5 README v1 (by Dec 16). Make the GitHub repo public or shareable before applying.
- M1 exit check (mock interview), deferred.

## Later (pull from `ROADMAP.md` when the previous module's exit check passes)
- **M5** Dec 16–24 — Ollama embeddings + DeepSeek chat, user-scoped tools, policy RAG, eval suite (12–15 cases), guardrails, cost/latency metrics, timeout fallback, MCP server, React chat page. M5-04 skipped.
- **M4** Dec 25–27 — outbox, Kafka, shipment consumer, idempotent consumer, DLT; optional SSE order status.
- **M3** Dec 28–29 — payment states, fake provider, split transactions, Resilience4j, compensation.
- **M6/M7** Dec 29–30 — `@Cacheable` catalog, Dockerfile + compose + final README; optional k6.
- **Interview mode** Dec 31–Jan 3 — mocks, HLD, 1 LLD, 5 STAR stories, Angular + React refresh, resume + portfolio.

## Done
- [x] **C00 Skeleton** — Gradle, Java 25, Boot 4, Flyway V1 seed, Testcontainers smoke test. (2026-10-27)
- [x] **M1-01 Oversell** — naive read-modify-write, 100 threads, stock 10: 79–83 oversold. → Lab 01 (2026-11-10)
- [x] **M1-03 Optimistic locking** — `@Version` + retry: 0 oversold; lost sales without retry. → Lab 02 step 1 (2026-11-10)
- [x] **M1-04 Pessimistic locking** — `PESSIMISTIC_WRITE`: 10 sold, 0 conflicts, honest "out of stock". Deadlock reasoned, not observed. → Lab 02 step 2 (2026-11-11)
- [x] **M1-02 Atomic conditional update** — `UPDATE ... WHERE stock >= ?`: 10 sold, 0 oversold, 90 honest "out of stock", no retry or lock. Speed vs pessimistic inconclusive. → Lab 02 step 3 (2026-11-24)
- [x] **M1-05 Isolation levels** — RU = RC: oversold 9 / 62–75. RR and Serializable: 0 oversold, 1 of 10 sold at 10 threads; `40001` → `CannotAcquireLockException`. → Lab 03 (2026-12-07)
- [x] **M1-06 @Transactional traps** — 5 traps + 2 controls, 10 tests (self-invocation, private, checked exception, `REQUIRES_NEW`, swallowed `REQUIRED` → `UnexpectedRollbackException`). Written by Claude Code on request. → Lab 04 (2026-12-07)
- [x] **M1-07 Comparison + ADR-001** — seven approaches compared; atomic conditional update chosen, Read Committed kept. Drafted by Claude Code on request. → Lab 05 (2026-12-10)
- [x] **M2-01 Spring Security + JWT** — Keycloak in compose, resource server, realm-roles converter; filter chain traced: 401 at `BearerTokenAuthenticationFilter` (bad token) or 401/403 via `ExceptionTranslationFilter`; JWKS fetched lazily. Setup generated. → Lab 06 (2026-12-10)
- [x] **M2-02 Product & cart CRUD** (generated) — products + owner-scoped cart, upserts on unique keys, 29 tests; `GET /cart` N+1 baseline (1 + 3 selects). → `docs/notes/m2-02-cart.md` (2026-12-11)
- [x] **M2-03 `POST /orders` from cart** — `placeOrder` by hand: cart row lock, atomic decrement in product id order, price snapshot, all-or-nothing; 37 tests. Without the sort 20/20 rounds deadlocked; without the cart lock 20/20 placed duplicate orders. Mock interview done. → Lab 07 (2026-12-11)

## Parking note

**Status & priorities (2026-12-11):** on the bench, full speed (~7.5 h/day). P0 = Interview Q&A prep (2.5 h/day; internal interviews can come any time), P1 = this project (3 h/day); on an interview day the build block is skipped. Build should finish by about Dec 30. Applying to Java backend roles from Dec 11; AI-flavoured roles after M5-05 (~Dec 20). Last commit for M2-03: `1862257`. Study notes and the Interview Q&A Bank are in Notion under Commerce Platform. Full M2-01 lab note (with predictions) is in commit `63b1b6a`.

**Session 2026-12-11 (Day 7):** M2-02 and M2-03 closed and pushed (last commit `06cf813`, CARDS.md trimmed). DSA: #11 and #42 (two pointers done). A lot of whiteboard recall: entities, schemas, records, sealed types written from memory. No Notion prep-doc edits seen today. **Next session:** pick the next card first (M2-04 is in Now; the breadth-question idea is open, see the session discussion), and start with the P0 prep doc.

**To do:**
- Say out loud: the Interview versions of M1-07, M2-01, M2-02 and M2-03 (all written by Claude Code), and the M2-03 open-question answer from the answer sheet headings.
- Recall the four M2-03 risks without notes on Dec 13–14.
- Notion Q&A Bank: add the four M2-03 risks; tighten the thin M1 answers; optional saved view filtered to Module = M1.
- Lab 02 step 2 says `SELECT ... FOR UPDATE`; Postgres actually receives `FOR NO KEY UPDATE` for `PESSIMISTIC_WRITE` (seen in M2-03). One-line correction.
- Mine, inside Prediction sections: Lab 03's "Predictions" should be a `## Prediction` heading; Lab 04 trap 3 has an unanswered `rollbackFor` prompt.
- Lab 05: check the three points (deadlock cells reasoned, not measured; "about half the attempts wasted" is from 10-thread runs only; M2-03 design agreed).

**Working agreements:**
- Theory first, plain language and diagrams, then 3–5 short predictions.
- I write the service-side method and say what the tests must prove; Claude writes the harness plumbing.
- Close each card with a mock interview and an answer sheet; answer open questions as Map → Flow → Risks → Limits, focused ones as Problem → Break → Fix → Proof → Trade-off.

**State to know:**
- `@Version` is on `Product`.
- `OversellTest`: only the two atomic rows are active. The eight isolation rows need `@Version` off to reproduce M1-05; the optimistic and pessimistic rows are commented out too.

**Open items:**
- M1-06: the two connections held during `REQUIRES_NEW` not measured (needs `pg_backend_pid()`; pool exhaustion is M3); its private-method test can't be told apart from self-invocation.
- M1-02: speed comparison inconclusive; `clearAutomatically` stale read reasoned, not tested.
- M1-05: retry on `40001` not run; nothing proves the Serializable setting is applied.
- `RetryingOrderPlacer`: three copied retry loops, stale Javadoc; no quantity check in `readCheckAndDecrement` or `InventoryService.placeOrder`.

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
## Answer sheet              (map, flow, risks, limits)
## Interview version (3–4 sentences)   ← required, every card
```
