# Commerce Lab — instructions for Claude Code

This is a learning lab, not a product. The owner is building engineering depth by hand, currently in a 30-day interview sprint (Dec 5, 2026 → Jan 3, 2027; about 3 h of build a day from Day 7 (Dec 11) after the Dec 11 revision; interview prep is the owner's P0, so some days have no build session; keep sessions focused on the card in Now).

## Always
- Read `CARDS.md` first. Work only on the card in **Now** unless told otherwise. `ROADMAP.md` holds the sprint plan; `docs/ROADMAP-full.md` holds the original full roadmap.
- Stack: Java 25, Spring Boot 4.x, Spring Data JPA, PostgreSQL, Flyway, Gradle (Kotlin DSL), JUnit 5, Testcontainers. From M5: Spring AI 2.0 with Ollama (embeddings, dev) and DeepSeek (tool calling, evals, demo) as profiles.

## Do NOT
- Write the hard parts of a card unless I explicitly say "generate": invariants, concurrency, transactions, idempotency, outbox/consumer logic, payment state transitions, AI tool user-scoping, guardrails and eval cases. I write these myself.
- Add dependencies, modules or infrastructure (Kafka, Redis, security, etc.) that the current card doesn't need.
- Edit the "Prediction" section of any lab note.

## Generate freely when the current card needs it (no "generate" keyword required)
- Entities for seeded tables, migrations, DTOs, config.
- Spring Security / JWT configuration, CRUD controllers and services marked *generate* in the roadmap, `ProblemDetail` error handling.
- Spring AI wiring (profiles, clients, vector store setup), the fake payment provider, Dockerfiles and compose files.
- The React (TypeScript) chat UI (M5-10).
Tell me what you generated so I can review it.

## Do
- Review and attack my code: race conditions, transaction boundaries, failure cases, missing tests, and for AI cards: unscoped tools, injection paths, weak eval cases. Point out problems; let me fix them.
- Answer "why" questions with explanations, not rewritten code.
- Push me for the card's Interview version (3–4 sentences) before closing it.
- When I say "close session": update the Parking note in `CARDS.md`, move finished cards to Done with the date, and nothing else. DSA is tracked in Notion, not in this repo.
