# Commerce Lab — Cards

Single source of truth for what's done and what's next. Lives in the repo, updated at the end of every session.

## Rules
- Card IDs follow `ROADMAP.md` (the 30-day sprint, Dec 5 → Jan 3; Days 1–10 are a 2–3 h/day ramp-up). Cut cards live in `docs/ROADMAP-full.md`.
- One card in **Now** at a time.
- A card = question → prediction → experiment → result → lab note (`docs/labs/NN-name.md`). Sprint mode: extra rounds only when a result surprises.
- New technology only enters when a card needs it. No card, no Kafka.
- End every session by updating the **Parking note**, even after a short day.
- Missed days: resume from the parking note. Drop a *theory* item, never an M5 card.

## Now
- [ ] **M2-01 Users + Spring Security + JWT** — *generate the config*, then trace the filter chain for one request. Steps to be agreed before anything is added.

## Next — M2 (Days 5–10, ramp-up; may slip into Day 11)
- M2-02 Product & cart CRUD (generate), M2-03 `POST /orders`, M2-04 validation + `ProblemDetail`, M2-05 `Idempotency-Key` (hand-written), M2-06 `GET /orders` + N+1. M1 exit check (mock interview) is deferred, to be picked up later.

## Later (pull cards from `ROADMAP.md` when the previous module's exit check passes)
- **M5** Days 11–18 — Spring AI (Ollama + DeepSeek), user-scoped tools, policy RAG, hybrid product search, eval suite, guardrails, cost/latency + model comparison, fallback, MCP server, SSE + Angular chat
- **M4** Days 19–21 — dual write, outbox, Kafka, idempotent consumer, DLT
- **M3** Days 22–23 — states, fake slow payment, pool exhaustion, Resilience4j, compensation
- **M6/M7** Day 24 — Redis cache-aside, Dockerfile + full compose + README
- **Interview mode** Days 25–30 — mocks, HLD/LLD, STAR stories, Angular refresh, resume + portfolio

## Done
- [x] **C00 Skeleton** — Gradle, Java 25, Boot 4, Flyway V1 product seed, Testcontainers smoke test. (2026-10-27)
- [x] **M1-01 Oversell** — naive read-modify-write under 100 concurrent requests, stock 10; 79–83 units oversold. → `docs/labs/01-oversell.md` (2026-11-10)
- [x] **M1-03 Optimistic locking** — `@Version` + retry; 0 oversold on all runs, lost sales without retry. → `docs/labs/02-fixing-oversell.md` step 1 (2026-11-10)
- [x] **M1-04 Pessimistic locking** — `SELECT ... FOR UPDATE`; 10 sold, 0 conflicts, honest "out of stock". Deadlock explained by reasoning only (test dropped as too complex, not observed). → `docs/labs/02-fixing-oversell.md` step 2 (2026-11-11)
- [x] **M1-02 Atomic conditional update** — `UPDATE ... WHERE id = ? AND stock >= ?`, check rows affected. 10 sold, 0 oversold, 90 honest "out of stock", no retry or lock. Speed vs pessimistic inconclusive (one round, warm-up), prediction 4 not supported. → `docs/labs/02-fixing-oversell.md` step 3 (2026-11-24)
- [x] **M1-05 Isolation levels** — naive read-modify-write at all four levels, no retry, `@Version` off for the run. Read Uncommitted = Read Committed: oversold 9 (10 threads) and 62–75 (100 threads). Repeatable Read and Serializable: 0 oversold, identical for one row; 1 of 10 sold at 10 threads, 10 of 10 at 100 threads with 34–36 conflicts. `40001` surfaces as `CannotAcquireLockException`. Retry not run (sprint cut). → `docs/labs/03-isolation-levels.md` (2026-12-07)
- [x] **M1-06 @Transactional traps** — five traps plus two controls in `TransactionalTrapsTest`, 10 tests. Self-invocation and private: no transaction, row stays (autocommit). Package-private: transactional. Checked exception commits unless `rollbackFor`. `REQUIRES_NEW` on another bean: audit survives the outer rollback (different transaction ids); on the same bean it is ignored. Swallowed inner `REQUIRED` exception: `UnexpectedRollbackException`, everything rolled back. Trap code and lab note written by Claude Code on request, not by hand. → `docs/labs/04-transactional-traps.md` (2026-12-07)
- [x] **M1-07 Compare all approaches + ADR** — comparison table of seven approaches from the Lab 01–03 numbers (timings left out) plus ADR-001: atomic conditional update for the stock counter, Read Committed kept. Drafted by Claude Code on request; Interview version not yet said out loud, mock interview deferred. → `docs/labs/05-comparison-adr.md` (2026-12-10)

## Parking note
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
