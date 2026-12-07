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
- [ ] **M1-07 Compare all approaches + ADR** — several rounds in one run (closes the M1-02 speed question), comparison table, short ADR. Then flash-sale design exercise.

## Next — M1 finish (Days 1–4, ramp-up)
- (none: M1-07 is the last M1 card. M2 follows once the M1 exit check passes.)

## Later (pull cards from `ROADMAP.md` when the previous module's exit check passes)
- **M2** Days 5–10 (ramp-up) — Security + JWT (generated), cart CRUD (generated), `POST /orders`, `Idempotency-Key` (hand-written), N+1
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

## Parking note
Session 2026-12-07 (Day 3 of the sprint; ramp-up, 2–3 h/day). M1-05 and M1-06 both closed today. M1 finish (planned Days 1–4) has one card left. Old roadmap is in `docs/ROADMAP-full.md`. Next: M1-07 compare all approaches + ADR.

**Before starting M1-07 (15 min):** M1-06 was understood by reading, not by writing. Rewrite trap 1 and its control from a blank file without looking, and for each other trap say what the test would show if the trap did not exist. If trap 1 is a struggle, do the same for trap 4. Suggested split from M1-07 on: I write the service-side method and say what the test must prove; Claude writes fiddly harness plumbing.

**M1-05 and M1-06 work is committed (not pushed).** M1-06 added `TransactionalTrapsTest`, `TrapService`, `TrapAuditService` (all test-only, with a test-only `trap_log` table) and `docs/labs/04-transactional-traps.md`.

**State to know:** `@Version` is on `Product`. In `OversellTest` only the two atomic rows are active. The eight isolation rows are commented out and need `@Version` off to reproduce the M1-05 numbers. The optimistic and pessimistic rows are also commented out.

**Open items:** M1-06 did not measure the two connections held during `REQUIRES_NEW` (needs `pg_backend_pid()`; pool exhaustion is M3), and its private-method test cannot be told apart from self-invocation. M1-02 speed comparison needs several rounds in one run (M1-07); the `clearAutomatically` stale-read effect is reasoned, not tested; retry on `40001` not run (cut); nothing proves the Serializable setting is applied (one row cannot tell it from Repeatable Read); review nits left: three copied retry loops in `RetryingOrderPlacer`, its stale Javadoc, no quantity check in `readCheckAndDecrement` or `placeOrder`. Study notes are in Notion under Commerce Platform (isolation levels note, merged 2026-12-07; `@Transactional` traps note, written 2026-12-07 before the experiment, lab results not yet added).

## DSA log (target ~50 by Jan 3: 1/day in ramp-up, 2 mediums/day after)
| Dates | Target | Done | Patterns |
|---|---|---|---|
| 2026-10-26 | — | 0 | |
| Dec 5–14 (ramp-up) | 10 | | arrays/hashing, two pointers, sliding window |
| Dec 15–21 | 14 | | stack, binary search, linked list |
| Dec 22–28 | 14 | | trees (BFS/DFS), heaps/top-k, intervals |
| Dec 29–Jan 3 | 12 | | graphs (BFS/DFS, topo sort), 1D DP, revision |

Per problem, one line: `name — pattern — the insight that cracked it`.

| Date | Problem | Pattern | Insight |
|---|---|---|---|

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
