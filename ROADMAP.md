# Commerce Lab — 30-Day Interview Roadmap (Dec 5, 2026 → Jan 3, 2027)

The map for the interview sprint. `CARDS.md` is the daily execution list; this file says **what each module covers and why**. The original 7-module roadmap (all cards, ~2.5 h/day pace) is kept in `docs/ROADMAP-full.md`; cards cut here can resume from it after the sprint.

**Revised 2026-12-11 (Day 7):** on the bench, so full speed from today instead of Dec 15. Each card is tagged **keep** (full depth), **simplify** or **skip**; plumbing and measurement experiments are trimmed, and React UI, CI, OpenAPI, observability and modern-Java usage are added. **Priorities (Dec 11):** P0 is the Interview Q&A prep doc, because internal interviews can be scheduled at any time; P1 is this project. On an internal-interview day, the build block is skipped. Daily routine outside the Build block follows the 20-day job search plan doc.

**Target role:** senior backend engineer (Java/Spring) building production AI systems. Not DSA-heavy product companies.
**Rule zero:** nothing goes on the resume until it exists in this repo.

---

## Why this version

- The full roadmap had ~13 weeks of work left. The sprint has ~210 hours, shared with DSA, system design and mocks.
- **M5 (AI) moves up** so it is built before AI interview rounds start.
- **Lighter lab mode:** prediction → experiment → result (numbers) → interview version. Multiple rounds and extra experiments only when a result surprises.
- Anything marked *theory* is learned from reading + the "You'll be able to answer" list, not built.
- **Revision (Dec 11):** full time from Day 7. Simplifications free about 6–7 days, so the build finishes by about Dec 30 even with the prep doc as P0.

## Daily shape

**From Day 7 (Dec 11): ~7.5 h/day, prep doc first.** The 20-day job search plan doc has the full routine.

| Block | Time | What |
|---|---|---|
| Applications | 30 min | 10 targeted applications, recruiter replies |
| Prep doc (P0) | 2.5 h | 12–15 Q&A answers out loud, code typed from memory |
| Build (P1) | 3 h | Card in **Now** |
| DSA | 45 min | 1 easy/medium problem; log in Notion |
| SQL / Java 8 | 30 min | Alternate days, written by hand first |

---

## Timeline

| Days | Dates | Module | Outcome |
|---|---|---|---|
| 1–6 | Dec 5–10 | M1, M2-01 | Done: concurrency labs, ADR-001, JWT security |
| 7–11 | Dec 11–15 | M2 finish + Foundations (X1–X4) | Authenticated users place idempotent orders; CI green; API browsable; metrics and virtual threads on |
| 12–20 | Dec 16–24 | **M5** (01–03, 05–10) | Assistant with scoped tools, RAG, evals, guardrails, metrics, fallback, React chat page, MCP server; README v1 (X5) on Dec 16 |
| 21–23 | Dec 25–27 | M4 trimmed | Order events reach shipment reliably via outbox + Kafka |
| 24–25 | Dec 28–29 | M3 thin + M6-01 | Checkout survives payment failures; catalog cached |
| 26 | Dec 30 | M7-01 | Whole stack runs with one command; README final |
| 27–30 | Dec 31–Jan 3 | Interview mode | Mocks, design, stories, resume, portfolio |

**Applying:** Java backend roles from Dec 11 (no AI claims needed). AI-flavoured roles once M5-05 passes (~Dec 20).
**If behind (e.g. interview days):** cut in this order — M6/M7 extras (k6, cache), M3 down to M3-01 and M3-05, M4-07 SSE, M5-09 MCP. Never cut M5-02, M5-03, M5-05, M5-06, M2-05 or M4-02.

---

## M1 — Inventory under concurrency · DONE (Dec 10)

Done: M1-01 oversell, M1-02 atomic update, M1-03 optimistic, M1-04 pessimistic.

- [x] M1-05 Isolation levels: `REPEATABLE READ` / `SERIALIZABLE` serialization failures
- [x] M1-06 `@Transactional` traps: self-invocation, private methods, checked exceptions, `REQUIRES_NEW` — one test each
- [x] M1-07 Comparison table (correctness, failure behaviour, deadlock risk) from the existing lab numbers + short ADR

*Ramp-up cut:* the optional serialization-failure retry experiment in M1-05; the multi-round throughput benchmark in M1-07 (laptop timings are too noisy to defend, so the M1-02 speed question stays "inconclusive").

*Theory:* deadlock with two products in opposite order (already reasoned).
**You'll be able to answer:** What is a lost update? How do you prevent overselling? Optimistic vs pessimistic — when each? Why might `@Transactional` silently do nothing?
**Design exercise:** Flash sale — 50k users, 100 items. *Moved to Interview mode (Days 25–30).*
**Known open items, not chased:** `pg_backend_pid` measurement in M1-06, retry on `40001`, the M1-02 speed comparison.

## M2 — Orders API & users (trimmed) · Days 7–11

- [x] M2-01 Users + Spring Security + JWT (Dec 10)
- [x] M2-02 Product & cart CRUD — **simplify:** already generated and staged; review, commit, no lab note
- [ ] M2-03 `POST /orders` from cart — **keep**, design from ADR-001; order status as a sealed type, DTOs as records; short note (Result + Interview version)
- [ ] M2-04 Validation + `ProblemDetail` errors — *generate*
- [ ] M2-05 `Idempotency-Key` — **keep, hand-written:** unique constraint, concurrent double-submit, response replay; skip timing measurements
- [ ] M2-06 `GET /orders` paginated; one N+1 repro, one fix — **keep, short**

*Theory:* filters vs interceptors vs AOP.
**You'll be able to answer:** How does Spring Security authenticate a request? What's N+1 and how do you find it? How do idempotency keys work?
**Design exercise:** HLD of an idempotency layer → weekly system design practice.

## Foundations (new) · Days 7–12, alongside M2

- [ ] X1 CI: GitHub Actions workflow running build + tests (Testcontainers) on every push — *generate*
- [ ] X2 OpenAPI / Swagger UI with springdoc — *generate*
- [ ] X3 Observability: Actuator health (liveness/readiness), Micrometer metrics (request latency, orders placed), trace ID in every log line — *generate wiring*; choose the custom metrics yourself
- [ ] X4 Virtual threads on (`spring.threads.virtual.enabled=true`); one README line on what you observed
- [ ] X5 Root `README.md` v1 by Dec 16: what it is, architecture diagram, how to run, M1/M2 results; updated after each module
- [ ] Repo `sandeepjoshi22/commerce` public (or shareable) before applying

**Modern Java in all new code (no extra card):** records for DTOs, events and tool inputs; sealed types + pattern-matching `switch` for order/payment states; optional structured concurrency in the assistant.

## M5 — AI order-support assistant (centrepiece) · Days 12–20

**Stack:** Spring AI 2.0 (Boot 4.1). Ollama for embeddings only; DeepSeek for chat, tool calling and the demo.

- [ ] M5-01 Spring AI setup; structured output into Java records — *generate wiring* — **simplify:** one provider per job, no running everything on both
- [ ] M5-02 Tools: `getOrders`, `getOrderStatus`, `cancelOrder` — **keep, hand-written user scoping** (the model never chooses whose data); tool inputs/outputs as records
- [ ] M5-03 RAG over return/shipping policy docs, pgvector, answers with citations — **keep;** one chunking strategy, note the alternatives
- [ ] M5-04 Hybrid product search (RRF + reranking) — **skip;** plain vector search only if time allows. RRF and reranking become theory
- [ ] M5-05 Eval suite as JUnit tests — **simplify:** 12–15 cases (expected tool + expected answer facts), recall@k on policy RAG; LLM-judge faithfulness only if time allows
- [ ] M5-06 Guardrails — **keep:** prompt injection via a product description, confirmation before cancel; hallucinated order id covered by a scoping test
- [ ] M5-07 Tokens, cost, latency per request as Micrometer metrics (uses X3) — **simplify:** drop the Ollama-vs-DeepSeek eval comparison and its ADR
- [ ] M5-08 Failures — **simplify:** LLM timeout + polite fallback message; no fallback model
- [ ] M5-09 MCP server exposing the commerce tools — **keep small** (2–3 h, Spring AI MCP server starter)
- [ ] M5-10 **React** (TypeScript) chat page calling the assistant — *generate the UI*; no SSE streaming; no longer stretch

*Theory:* embeddings & vector indexes (HNSW vs IVF), RAG vs fine-tuning, hybrid search + RRF + reranking (from M5-04), ReAct, agent memory, single vs multi-agent.
**You'll be able to answer:** How do you evaluate an LLM feature? Key RAG design decisions? How do you stop an agent taking unauthorized actions? How do you control LLM cost and latency?
**Design exercises:** customer-support agent at scale; enterprise RAG over 10M documents; LLM gateway → weekly system design practice.
**Exit check:** eval suite passes, one injection attack resisted, cost/latency numbers in the README.

## M4 — Reliable events (trimmed) · Days 21–23

- [ ] M4-01 Dual-write problem — **skip the experiment;** explain it in the README
- [ ] M4-02 Transactional outbox + poller — **keep, hand-written**
- [ ] M4-03 Kafka in Docker Compose; `OrderPlaced` keyed by orderId — **keep**
- [ ] M4-04 Shipment consumer (single instance) — **keep**
- [ ] M4-05 Idempotent consumer (`processed_events`) — **keep;** skip the kill-the-consumer experiment
- [ ] M4-06 Retries + dead-letter topic via Spring Kafka `DefaultErrorHandler` — *generate config*
- [ ] M4-07 *(optional)* Order-status updates to the React page over SSE — answers the real-time dashboard question

*Theory:* partition assignment and rebalancing, ordering when keyed wrong, outbox vs CDC, exactly-once, consumer lag. One-paragraph ADR: was Kafka justified?
**Design exercise:** notification system → weekly system design practice.

## M3 — Checkout & payments (thin) · Days 24–25

- [ ] M3-01 Payment states as a sealed type (or enum) + one transition method that rejects illegal moves; test two illegal transitions — **simplify**
- [ ] M3-02 Fake payment provider with configurable latency and failures — *generate*
- [ ] M3-03 Long transaction across the slow call — **skip the pool-exhaustion experiment;** split the transactions and be able to explain why
- [ ] M3-04 Timeouts + retry with backoff (Resilience4j) — **simplify:** config-level
- [ ] M3-05 Compensation: payment fails → release stock — **simplify**

*Theory:* saga vs 2PC, reservation expiry with two instances, unknown outcome + reconciliation.
**Design exercise:** payment system (HLD) → weekly system design practice.

## M6/M7 — Performance & deploy (slim) · Days 25–26

- [ ] M6-01 Redis cache-aside for the catalog with `@Cacheable` + eviction on update — **simplify:** skip the stampede experiment
- [ ] M7-01 Multi-stage Dockerfile + full `docker-compose` (app, Postgres/pgvector, Kafka, Redis, Keycloak); README final with architecture diagram — **keep**
- [ ] *(optional)* One k6 run on `POST /orders`: p95 latency and throughput into the README

*Theory:* `EXPLAIN ANALYZE` and composite index column order, k6 + p99, OpenTelemetry tracing, K8s probes and rolling deploys, AWS mapping.

## Interview mode · Days 27–30

- [ ] Mocks: dates in the 20-day job search plan doc (core Java + Spring, system design, AI round, full loop)
- [ ] HLD practice: flash sale (50k users, 100 items; moved from M1), checkout at scale, notification, rate limiter, support agent, enterprise RAG
- [ ] LLD: **1** timed 90-min machine-coding run (was 3)
- [ ] **5** STAR stories (was 8; drafted in the Interview Q&A prep doc): Ruby→Java migration, Java/Boot upgrade, Keycloak RBAC, a production issue, mentoring or conflict
- [ ] Angular refresh (signals, control flow, standalone, RxJS) + React basics for the chat page questions
- [ ] Resume Projects section final pass; portfolio page linking this repo

---

## DSA track — ~50 problems

1 a day in ramp-up (~10), 2 mediums a day after (~40). Most-asked patterns only, in order: arrays/hashing → two pointers → sliding window → stack → binary search → linked list → trees (BFS/DFS) → heaps/top-k → intervals → graphs (BFS/DFS, topological sort) → 1D DP. Backtracking and 2D DP: light pass at most. Pick from the medium tier of Blind 75 / NeetCode 150.

## Resume checkpoints (only what exists)

| After | Add to Projects |
|---|---|
| M1 | Concurrency lab: oversell reproduced (79–83 units), fixed three ways, measured |
| M2 + X1–X3 | Idempotent order API with JWT security, CI, OpenAPI and metrics |
| M5-05 | RAG assistant with user-scoped tools and an eval suite (start applying to AI-flavoured roles ~Dec 20) |
| M5 done | Order-support agent: guardrails, cost/latency metrics, MCP server, React chat UI |
| M4/M3 | Outbox + Kafka; payment failure handling |

## Rules

1. One module at a time; meet its exit check, don't polish past it.
2. Hand-write invariants, concurrency, idempotency, tool scoping and guardrails. Generate plumbing.
3. Slipped a day? Resume at the parking note; drop a *theory* or optional item, never M5-02, M5-03, M5-05 or M5-06.
4. Every card ends with an Interview version (3–4 sentences you can say without notes).
5. Lab notes: hand-written cards keep Prediction → Result → Interview version; generated or simplified cards get Result + Interview version only.
6. Say each Interview version out loud before closing the card.
