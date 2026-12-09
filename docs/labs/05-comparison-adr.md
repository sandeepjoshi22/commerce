# Lab 05: Comparing the approaches + ADR

> Written by Claude Code on request (2026-12-10), from the numbers in Labs 01–03. No new experiment was run.

## Question

Every approach from Labs 01–03 measured side by side: which one should the stock counter use, and why?

All numbers below come from the same setup: product `id = 1`, starting `stock = 10`, threads released together by a latch, each ordering 1 unit, Hikari pool of 10, PostgreSQL 17 in Testcontainers.

## Comparison table

| Approach | Oversold (10 thr / 100 thr) | Sold (10 thr / 100 thr) | What a losing caller sees | Needs retry? | Locks: who waits, how long | Deadlock risk (two products, opposite order) | SQL statements per order | Source |
|---|---|---|---|---|---|---|---|---|
| Naive read-modify-write, Read Committed | **9 / 62–83** | 10 / 72–93 "succeeded" | Nothing. It "succeeds" and its write is lost | No (retry can't fix it) | Row lock only from the flush at commit; the second writer waits, then overwrites | Possible at flush (reasoned) | 2 (SELECT, UPDATE) | Lab 01, Lab 03 |
| Optimistic `@Version`, no retry | 0 / 0 | **1–2** / 10 | `ObjectOptimisticLockingFailureException`: "conflict", often while stock is still there (61–80 of 90 at 100 threads) | Yes, or sales are lost | No lock while working; a short row lock at flush | Low: locks only during flush, but possible (reasoned) | 2 per attempt | Lab 02 step 1 |
| Optimistic `@Version` + retry (10 attempts) | 0 / 0 | 10 / 10 | Honest "out of stock" (90 at 100 threads) once retries are used up | Built in | Same as above; about half the attempts wasted (22–26 attempts for 10 sales at 10 threads) | Low (reasoned) | 2 per attempt, about 2.5 attempts per sale | Lab 02 steps 1–2 |
| Pessimistic `SELECT … FOR UPDATE` | 0 / 0 | 10 / 10 | Honest "out of stock" (90 at 100 threads), after waiting in the queue | No | Row lock from the SELECT to commit: the **whole transaction**. Waiters hold a connection while blocked | **Yes, the classic case.** Postgres aborts one with `40P01` after `deadlock_timeout` (1 s). Prevent by locking in ascending id order (reasoned, not observed) | 2 | Lab 02 step 2 |
| Atomic `UPDATE … WHERE stock >= :qty` | 0 / 0 | 10 / 10 | Honest "out of stock" (90 at 100 threads) from 0 rows updated; `existsById` tells it apart from "not found" | No | Row lock from the UPDATE to commit; the method commits right after, so it is short | Only for multi-item orders updating rows in opposite order; same fix (sort ids). None for one row (reasoned) | **1** on success, 2 on failure | Lab 02 step 3 |
| Repeatable Read, naive code | 0 / 0 | **1** / 10 | `CannotAcquireLockException` [`40001`]: "conflict" (34 of 90 at 100 threads; 9 of 9 at 10) | Yes, whole transaction | Row lock at flush; stale writers aborted ("first updater wins") | Possible at flush; most losers fail with `40001` first (reasoned) | 2 per attempt | Lab 03 |
| Serializable, naive code | 0 / 0 | **1** / 10 | Same as Repeatable Read (36 conflicts at 100 threads) | Yes, whole transaction | Same as Repeatable Read, plus predicate tracking (no difference on one row) | Same as Repeatable Read (reasoned) | 2 per attempt | Lab 03 |

Read Uncommitted is left out: PostgreSQL runs it as Read Committed, and Lab 03 measured the same oversell (9 / 75).

Timings are left out on purpose. Every measured difference was tens of milliseconds, one round, with warm-up in the first case; the M1-02 speed question stays inconclusive (the multi-round benchmark was cut).

### What the table shows

1. **Three groups, not seven rows.**
   - *Broken:* naive at Read Committed. No error, wrong answer.
   - *Detect and abort:* optimistic, Repeatable Read, Serializable. Correct, but the loser gets a conflict and only a retry turns it back into a sale. Without retry, 10 buyers for 10 units got 1–2 sales.
   - *Prevent:* pessimistic and atomic. Correct, honest "out of stock", no retry code.
2. **Optimistic and atomic both give 0 oversold, but fail differently.** Optimistic checks a *version* ("did anyone touch this row?"), so any concurrent write is a conflict, even when stock is plenty. Atomic checks the *business rule* (`stock >= qty`) against the latest committed row, so it only fails when the rule is really broken.
3. **Repeatable Read and Serializable match on one row** because the only conflict is two writes to the same row, which both catch. Serializable only adds something for rules spanning several rows (write skew, e.g. "total reserved across warehouses ≤ N").
4. **Pessimistic vs atomic is about lock length.** Both queue writers on the row. Pessimistic holds the lock from the read; atomic holds it from the write. That only matters once there is work between read and write.

## ADR-001: Concurrency control for the stock counter

*ADR = Architecture Decision Record: a short note that records one design decision, its context, the options considered and the consequences.*

**Status:** Accepted (2026-12-10)

**Context.** Orders decrement `product.stock`. Under concurrent orders for the same product, the naive JPA read-modify-write oversold 79–83 units of a stock of 10 (Lab 01). The rule is a single-row check-and-decrement: `stock >= qty`, then `stock -= qty`. Popular products will be hot rows. Callers must get an honest reason when an order is refused.

**Options considered.** Optimistic locking with retry, pessimistic locking, atomic conditional update, raising the isolation level (see the table).

**Decision.** Use the **atomic conditional update**:

```sql
UPDATE product SET stock = stock - :qty, version = version + 1
WHERE id = :id AND stock >= :qty
```

1 row updated = sold; 0 rows = check existence, then "not found" or "out of stock". Keep the default Read Committed isolation and keep `@Version` on `Product` for the other write paths.

**Why.**
- 0 oversold at 10 and 100 threads, and every refusal is an honest "out of stock" (Lab 02 step 3).
- No retry code and no explicit lock; the database re-evaluates the `WHERE` clause against the latest committed row.
- One statement on the happy path, and the row lock lasts only from the UPDATE to commit.

**Why not the others.**
- *Optimistic + retry:* correct, but on a hot row about half the attempts are thrown away, and it needs retry limits, jitter and a separate bean. Kept for ordinary entity edits where conflicts are rare.
- *Pessimistic:* also correct and honest, but holds the lock for the whole transaction and carries the deadlock risk with multi-row orders. Kept for cases with real logic between read and write.
- *Isolation level:* behaves like optimistic without retry (1 of 10 sold) and changes behaviour for the whole transaction, not just this row.

**Consequences.**
- The bulk update bypasses Hibernate: no `@Version` check on this path, so `version = version + 1` is written by hand, and a `Product` already loaded in the same persistence context can show stale stock (`clearAutomatically` if that ever matters).
- 0 rows has two causes; telling them apart costs a second query on the failure path only.
- **Multi-item orders (M2-03):** each item is its own atomic UPDATE in one transaction; any 0 means roll back the whole order. To avoid deadlocks, update items in ascending product id order.
- **Revisit when** the stock rule stops fitting one `WHERE` clause (reservations with expiry, per-warehouse stock, rules across several rows): then pessimistic locking with ordered ids, or Serializable for cross-row rules. Extreme flash-sale contention on one row (one lock queue for everyone) is the Interview-mode design exercise.

## Not covered

- Deadlock behaviour is reasoned for every row, not observed in a test.
- Speed: inconclusive, see above.
- Retry on `40001` for Repeatable Read / Serializable was not run.

## Interview version (3–4 sentences)

*Draft. Say it out loud in your own words before closing the card.*

I reproduced the oversell with 100 concurrent buyers for 10 units: the naive JPA read-modify-write sold 79–83 units that didn't exist, with no error. Optimistic locking and Repeatable Read/Serializable all fixed it, but by aborting the loser, so without a retry 10 buyers for 10 units got only 1–2 sales; pessimistic locking and an atomic conditional `UPDATE … WHERE stock >= :qty` fixed it with no retry and an honest "out of stock" for everyone else. For a single stock counter I chose the atomic update: one statement, the row lock held only until commit, and 0 rows updated means out of stock. I'd switch to pessimistic locking (`SELECT … FOR UPDATE`) with ids locked in sorted order once there is real logic between the read and the write.
