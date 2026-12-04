# Commerce Lab — Cards

Single source of truth for what's done and what's next. Lives in the repo, updated at the end of every session.

## Rules
- Card IDs follow `ROADMAP.md` (the 30-day sprint, Dec 4 → Jan 2). Cut cards live in `docs/ROADMAP-full.md`.
- One card in **Now** at a time.
- A card = question → prediction → experiment → result → lab note (`docs/labs/NN-name.md`). Sprint mode: extra rounds only when a result surprises.
- New technology only enters when a card needs it. No card, no Kafka.
- End every session by updating the **Parking note**, even after a short day.
- Missed days: resume from the parking note. Drop a *theory* item, never an M5 card.

## Now
- [ ] **M1-05 Isolation levels** — `REPEATABLE READ` / `SERIALIZABLE` serialization failures. Predictions written in `docs/labs/03-isolation-levels.md`; run the experiment. (Day 1, Dec 4)

## Next — M1 finish (Days 1–3)
- [ ] **M1-06 @Transactional traps** — self-invocation, private methods, checked-exception rollback, `REQUIRES_NEW`. One test each.
- [ ] **M1-07 Compare all approaches + ADR** — several rounds in one run (closes the M1-02 speed question), comparison table, short ADR. Then flash-sale design exercise.

## Later (pull cards from `ROADMAP.md` when the previous module's exit check passes)
- **M2** Days 4–7 — Security + JWT (generated), cart CRUD (generated), `POST /orders`, `Idempotency-Key` (hand-written), N+1
- **M5** Days 8–16 — Spring AI (Ollama + DeepSeek), user-scoped tools, policy RAG, hybrid product search, eval suite, guardrails, cost/latency + model comparison, fallback, MCP server, SSE + Angular chat
- **M4** Days 17–20 — dual write, outbox, Kafka, idempotent consumer, DLT
- **M3** Days 21–23 — states, fake slow payment, pool exhaustion, Resilience4j, compensation
- **M6/M7** Days 24–25 — Redis cache-aside, one index fix, Dockerfile + full compose + README
- **Interview mode** Days 26–30 — mocks, HLD/LLD, STAR stories, Angular refresh, resume + portfolio

## Done
- [x] **C00 Skeleton** — Gradle, Java 25, Boot 4, Flyway V1 product seed, Testcontainers smoke test. (2026-10-27)
- [x] **M1-01 Oversell** — naive read-modify-write under 100 concurrent requests, stock 10; 79–83 units oversold. → `docs/labs/01-oversell.md` (2026-11-10)
- [x] **M1-03 Optimistic locking** — `@Version` + retry; 0 oversold on all runs, lost sales without retry. → `docs/labs/02-fixing-oversell.md` step 1 (2026-11-10)
- [x] **M1-04 Pessimistic locking** — `SELECT ... FOR UPDATE`; 10 sold, 0 conflicts, honest "out of stock". Deadlock explained by reasoning only (test dropped as too complex, not observed). → `docs/labs/02-fixing-oversell.md` step 2 (2026-11-11)
- [x] **M1-02 Atomic conditional update** — `UPDATE ... WHERE id = ? AND stock >= ?`, check rows affected. 10 sold, 0 oversold, 90 honest "out of stock", no retry or lock. Speed vs pessimistic inconclusive (one round, warm-up), prediction 4 not supported. → `docs/labs/02-fixing-oversell.md` step 3 (2026-11-24)

## Parking note
Switched to the 30-day interview sprint (2026-12-04): `ROADMAP.md` replaced, old roadmap moved to `docs/ROADMAP-full.md`. Next: run M1-05 against the predictions already in `docs/labs/03-isolation-levels.md` (staged, not committed). Open items: M1-02 speed comparison needs several rounds in one run (M1-07); the `clearAutomatically` stale-read effect is reasoned, not tested. M1-02 is committed (`438a7e7`).

## DSA log (target ~48 mediums by Jan 2; ~12/week, 2/day)
| Week of | Target | Done | Patterns |
|---|---|---|---|
| 2026-10-26 | — | 0 | |
| 2026-12-04 | 12 | | arrays/hashing, two pointers |
| 2026-12-11 | 12 | | sliding window, stack, binary search |
| 2026-12-18 | 12 | | linked list, trees (BFS/DFS), heaps/top-k |
| 2026-12-25 | 12 | | intervals, graphs (BFS/DFS, topo sort), 1D DP |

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
