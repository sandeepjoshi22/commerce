# Commerce Lab — 30-Day Interview Roadmap (Dec 4, 2026 → Jan 2, 2027)

The map for the interview sprint. `CARDS.md` is the daily execution list; this file says **what each module covers and why**. The original 7-module roadmap (all cards, ~2.5 h/day pace) is kept in `docs/ROADMAP-full.md`; cards cut here can resume from it after the sprint.

**Target role:** senior backend engineer (Java/Spring) building production AI systems. Not DSA-heavy product companies.
**Rule zero:** nothing goes on the resume until it exists in this repo.

---

## Why this version

- The full roadmap had ~13 weeks of work left. The sprint has ~210 hours, shared with DSA, system design and mocks.
- **M5 (AI) moves up** so it is built before AI interview rounds start.
- **Lighter lab mode:** prediction → experiment → result (numbers) → interview version. Multiple rounds and extra experiments only when a result surprises.
- Anything marked *theory* is learned from reading + the "You'll be able to answer" list, not built.

## Daily shape (~7 h)

| Block | Time | What |
|---|---|---|
| DSA | 1 h | 2 mediums, pattern order below; log in `CARDS.md` |
| Build | 4 h | Card in **Now** |
| Theory | 1 h | Current module's "You'll be able to answer" list + design exercise |
| Drill | 0.5–1 h | Say answers out loud; write the lab note's Interview version |

---

## Timeline

| Days | Dates | Module | Outcome |
|---|---|---|---|
| 1–3 | Dec 4–6 | M1 finish | Never oversells; every approach defended with numbers |
| 4–7 | Dec 7–10 | M2 trimmed | Authenticated users place orders; retries never double-order |
| 8–16 | Dec 11–19 | **M5 expanded** | Order-support assistant: tools, RAG, product search, evals, guardrails |
| 17–20 | Dec 20–23 | M4 trimmed | Order events reach shipment reliably via outbox + Kafka |
| 21–23 | Dec 24–26 | M3 trimmed | Checkout survives slow/failed payments |
| 24–25 | Dec 27–28 | M6/M7 slim | Cached, one query tuned, whole stack runs with one command |
| 26–30 | Dec 29–Jan 2 | Interview mode | Mocks, design, stories, resume, portfolio |

**Start applying ~Dec 17 (day 14)**, once M5-05 (eval suite) passes.

---

## M1 — Inventory under concurrency (finish) · Days 1–3

Done: M1-01 oversell, M1-02 atomic update, M1-03 optimistic, M1-04 pessimistic.

- [ ] M1-05 Isolation levels: `REPEATABLE READ` / `SERIALIZABLE` serialization failures
- [ ] M1-06 `@Transactional` traps: self-invocation, private methods, checked exceptions, `REQUIRES_NEW` — one test each
- [ ] M1-07 Comparison table (correctness, throughput over several rounds, failure behaviour, deadlock risk) + short ADR

*Theory:* deadlock with two products in opposite order (already reasoned).
**You'll be able to answer:** What is a lost update? How do you prevent overselling? Optimistic vs pessimistic — when each? Why might `@Transactional` silently do nothing?
**Design exercise:** Flash sale — 50k users, 100 items.

## M2 — Orders API & users (trimmed) · Days 4–7

- [ ] M2-01 Users + Spring Security + JWT — *generate the config*, then trace the filter chain for one request
- [ ] M2-02 Product & cart CRUD — *generate*, review against a checklist
- [ ] M2-03 `POST /orders` from cart: orders + order_items, price snapshot, `BigDecimal` totals; reuse M1 stock decrement
- [ ] M2-04 Validation + `ProblemDetail` errors — *generate*
- [ ] M2-05 `Idempotency-Key` — **hand-written**: unique constraint, concurrent double-submit, response replay
- [ ] M2-06 `GET /orders` paginated; reproduce and fix N+1

*Theory:* filters vs interceptors vs AOP (old M2-07).
**You'll be able to answer:** How does Spring Security authenticate a request? What's N+1 and how do you find it? How do idempotency keys work?
**Design exercise:** HLD of an idempotency layer for a public payments API.

## M5 — AI order-support assistant (expanded centrepiece) · Days 8–16

**Stack:** Spring AI 2.0 (Boot 4.1). Ollama for embeddings + everyday dev; DeepSeek API for multi-step tool calling, LLM-as-judge and the final demo. Provider is a profile switch.

- [ ] M5-01 Spring AI setup with `ollama` and `deepseek` profiles; structured output into Java records — *generate wiring*
- [ ] M5-02 Tools: `getOrders`, `getOrderStatus`, `cancelOrder` — **user scoping hand-written** (the model never chooses whose data)
- [ ] M5-03 RAG over return/shipping policy docs: chunking choices, pgvector, answers with citations
- [ ] M5-04 Semantic product search: hybrid (Postgres full-text + vector, merged with RRF), then reranking; compare result quality
- [ ] M5-05 **Eval suite as JUnit tests:** 25–30 cases (expected tool / expected answer facts), retrieval recall@k, faithfulness via LLM judge
- [ ] M5-06 Guardrails: prompt injection via a product description, confirmation before cancel, hallucinated order id
- [ ] M5-07 Log tokens, cost, latency per request; **run the eval suite on Ollama vs DeepSeek**; ADR on which model where
- [ ] M5-08 Failures: LLM timeout, malformed structured output → fallback model
- [ ] M5-09 MCP server exposing the commerce tools
- [ ] M5-10 SSE streaming + minimal Angular chat UI — *generate the UI*

*Theory:* embeddings & vector indexes (HNSW vs IVF), RAG vs fine-tuning, ReAct, agent memory, single vs multi-agent.
**You'll be able to answer:** How do you evaluate an LLM feature? Key RAG design decisions? How do you stop an agent taking unauthorized actions? How do you control LLM cost and latency?
**Design exercises:** Customer-support agent at scale; enterprise RAG over 10M documents; LLM gateway.
**Exit check:** eval suite passes, one injection attack resisted, Ollama-vs-DeepSeek numbers written down.

## M4 — Reliable events (trimmed) · Days 17–20

- [ ] M4-01 Reproduce the dual-write problem
- [ ] M4-02 Transactional outbox + poller
- [ ] M4-03 Kafka in Docker Compose; `OrderPlaced` keyed by orderId
- [ ] M4-04 Shipment consumer, 2 instances: observe partition assignment/rebalancing (short)
- [ ] M4-05 Duplicates: kill consumer before offset commit → idempotent consumer (`processed_events`)
- [ ] M4-06 Retries, dead-letter topic, poison message

*Theory:* ordering when keyed wrong, outbox vs CDC, exactly-once, consumer lag. One-paragraph ADR: was Kafka justified?
**Design exercise:** Notification system.

## M3 — Checkout & payments (trimmed) · Days 21–23

- [ ] M3-01 Order/payment states; transitions enforced in code, illegal ones tested
- [ ] M3-02 Fake payment provider with configurable latency and failures — *generate*
- [ ] M3-03 Hold a tx across the slow call → observe pool exhaustion → split transactions
- [ ] M3-04 Timeouts + retry with backoff (Resilience4j); why retrying non-idempotent calls is dangerous
- [ ] M3-05 Compensation: payment fails → release stock

*Theory:* saga vs 2PC, reservation expiry with two instances, unknown outcome + reconciliation.
**Design exercise:** Payment system (HLD).

## M6/M7 — Performance & deploy (slim) · Days 24–25

- [ ] M6-01 Redis cache-aside for catalog; invalidation; stampede
- [ ] M6-02 `EXPLAIN ANALYZE` one slow query; fix with an index (composite column order)
- [ ] M7-01 Multi-stage Dockerfile + full `docker-compose` (app, Postgres/pgvector, Kafka, Redis); README with architecture diagram

*Theory:* k6 + p99, Micrometer/OpenTelemetry, K8s probes and rolling deploys, AWS mapping.

## Interview mode · Days 26–30

- [ ] Mocks: 1 system design, 1 AI/LLM, 1 Java/Spring deep dive
- [ ] HLD practice: checkout at scale, notification, rate limiter, support agent, enterprise RAG
- [ ] LLD: 3 timed 90-min machine-coding runs
- [ ] 8 STAR stories: Ruby→Java migration, Java 25/Boot 4 upgrade, Keycloak RBAC, mentoring, conflict, failure, estimation, a production issue
- [ ] Angular refresh: signals, change detection, standalone components, RxJS operators (2 sessions)
- [ ] Resume Projects section final pass; portfolio page linking this repo

---

## DSA track — ~48 mediums

Most-asked patterns only, in order: arrays/hashing → two pointers → sliding window → stack → binary search → linked list → trees (BFS/DFS) → heaps/top-k → intervals → graphs (BFS/DFS, topological sort) → 1D DP. Backtracking and 2D DP: light pass at most. Pick from the medium tier of Blind 75 / NeetCode 150.

## Resume checkpoints (only what exists)

| After | Add to Projects |
|---|---|
| M1 | Concurrency lab: oversell reproduced (79–83 units), fixed three ways, measured |
| M2 | Idempotent order API |
| M5-05 | RAG + hybrid product search with an eval suite (start applying) |
| M5 done | Order-support agent: user-scoped tools, guardrails, MCP, model comparison numbers |
| M4/M3 | Outbox + Kafka; payment failure handling |

## Rules

1. One module at a time; meet its exit check, don't polish past it.
2. Hand-write invariants, concurrency, idempotency, tool scoping and guardrails. Generate plumbing.
3. Slipped a day? Resume at the parking note and drop a *theory* item, never an M5 card.
4. Every card ends with an Interview version (3–4 sentences you can say without notes).
