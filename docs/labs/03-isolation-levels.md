# Lab 03: Isolation levels

## Question

Does a stricter isolation level stop the oversell on a naive read-modify-write, and what does the application see when it does?

Predictions
1. Oversell count
  - READ UNCOMMITTED & READ COMMITTED:  80+, final stock: 5-10
  - REPEATABLE READ:  5-10, final stock: 5-10
  - SERIALIZABLE:  10, final stock: 0

2. FAILURES:
   - I feel only REPEATABLE READ will give exception other than out of stock and i am not aware of the name.
   - Serilizable will execute requests one after the other, so i feel it may time out and give some exception other than out of stock
   - not very sure about failures as the topic is not very familier

3. Mechanism:
  - the later thread should throw an exception once it sees there is a change to the initial value. It is different to how serializable behaves

4. Cost of correctness:
   - i guess repeatable read and serializable wil give 0 oversell and only repeatable read will give exception when its core principle is violated and customers will be turned away even when there is stock available 

5. Comparison:
   - repeatable read looks close to optimistic locking where exception occurs due to version change
   - serializable looks close to optimistic locking where other threads wait for the current one

> The predictions above were written before I had studied the topic. The sections below stand on their own and do not score them.

## Experiment

Same setup as [Lab 01](01-oversell.md) and [Lab 02](02-fixing-oversell.md): product `id = 1`, starting `stock = 10`, threads released together by a latch, each ordering 1 unit. PostgreSQL 17 in Testcontainers, Hikari pool of 10 (default). Run on 2026-12-07, **one run per row**.

- `InventoryService.readCheckAndDecrement` is the naive path: `findById`, check `stock >= qty`, set an absolute stock value. Hibernate writes it at commit.
- Four public methods wrap it, one per level: `placeOrderReadUncommitted`, `placeOrderReadCommitted`, `placeOrderRepeatableRead`, `placeOrderSerializable`, each with `@Transactional(isolation = ...)`. The test picks the method. There is no dispatch method inside the bean, because that call would skip the Spring proxy and run at the default level.
- **`@Version` was commented out on `Product` for this run** and restored afterwards. With it on, Hibernate's `WHERE version = ?` rejects the stale write and the rows below would measure optimistic locking, not the isolation level. To re-run this lab, comment it out again.
- No retry: every row uses `maxAttempts = 1`. Repeatable Read and Serializable go through `RetryingOrderPlacer`, which with one attempt is a single plain call.
- Failures are counted by exception class plus the database SQLState.

> Run with `./gradlew test --tests OversellTest --rerun -i`. To reproduce these numbers, first uncomment the eight isolation rows in `OversellTest` and comment out `@Version` on `Product`. Both are back at their safe defaults now (rows commented out, `@Version` on), so a plain run only exercises the atomic rows.

## Result (numbers)

| Level | Threads | successes | finalStock | oversold | `CannotAcquireLockException` [40001] | `OutOfStockException` | Time |
|---|---|---|---|---|---|---|---|
| Read Uncommitted | 10 | 10 | 9 | **9** | 0 | 0 | 69 ms |
| Read Uncommitted | 100 | 85 | 0 | **75** | 0 | 15 | 125 ms |
| Read Committed | 10 | 10 | 9 | **9** | 0 | 0 | 12 ms |
| Read Committed | 100 | 72 | 0 | **62** | 0 | 28 | 48 ms |
| Repeatable Read | 10 | 1 | 9 | 0 | 9 | 0 | 12 ms |
| Repeatable Read | 100 | 10 | 0 | 0 | 34 | 56 | 60 ms |
| Serializable | 10 | 1 | 9 | 0 | 9 | 0 | 9 ms |
| Serializable | 100 | 10 | 0 | 0 | 36 | 54 | 58 ms |

Every row adds up: successes plus failures equals the thread count.

## Why

**Read Uncommitted and Read Committed both oversell.** PostgreSQL has no real Read Uncommitted and runs it as Read Committed. At 10 threads all ten read stock 10 and all ten wrote 9: ten sales, stock down by one. The second writer waits for the first one's row lock, then writes its stale value over the top. Nothing errors.

**Repeatable Read stops the oversell by failing the stale writers.** Each transaction's snapshot is fixed at its first statement. When it tries to update a row that someone else changed and committed after that snapshot, PostgreSQL refuses with SQLState `40001` ("first updater wins"). Spring surfaces it as `CannotAcquireLockException`. The name is misleading: no lock failed, a snapshot went stale.

**10 threads, 1 sale: the cost of that correctness.** The pool has 10 connections, so 10 threads are a single wave: all ten took their snapshot before anyone committed. One wave, one winner. One won, nine failed, and nine units stayed on the shelf while nine customers were turned away. No oversell, but lost sales.

**100 threads sold all 10 because of waves, not because it works better.** The pool has 10 connections, so 100 threads run in waves. Each wave has about one winner, and later waves start with a fresh snapshot and the new stock, so roughly ten waves gave ten sales. The rule of thumb: about one sale per wave, so 10 threads sell 1 and 100 threads sell 10. 34–36 customers were still told "conflict" rather than "out of stock".

**Serializable behaved exactly like Repeatable Read.** With one row, the only conflict is two writes to the same row, which Repeatable Read already catches. Serializable's extra checks only matter when a rule spans several rows (write skew). It did not queue requests and nothing timed out.

**Same shape as optimistic locking without retry (Lab 02, Step 1):** 1–2 of 10 sold at 10 threads, all 10 at 100 threads with most rejections being conflicts. Both detect the conflict at write time and abort the loser. The difference is who detects it: the database here, Hibernate's version check there.

**Timings mean nothing here.** Read Uncommitted looks slower only because it ran first and paid the warm-up. One run per row.

### Not covered

- **Retry on `40001`** (cut from the sprint). Expected to recover the lost sales at 10 threads, as it did for optimistic locking.
- **Telling Serializable apart from Repeatable Read.** A single row gives both the same behaviour, so this run does not prove the Serializable setting was applied. It would need the PostgreSQL error message or a multi-row write-skew case.

## Interview version (3–4 sentences)

PostgreSQL defaults to Read Committed, which allows lost updates: two transactions read the same stock, the second writer waits for the first one's row lock, and then overwrites it with a stale value. Repeatable Read and Serializable prevent that, because each transaction works from a snapshot taken at its first statement, and PostgreSQL aborts any write to a row that changed after that snapshot with SQLState `40001`, which Spring surfaces as `CannotAcquireLockException`. The application has to retry the whole transaction; in my lab, without a retry, 10 buyers for 10 units got 1 sale and 9 errors. So for a simple stock counter I'd use an atomic conditional `UPDATE` instead, and keep Serializable for rules that span several rows, where it also catches write skew.
