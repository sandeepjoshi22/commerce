# Lab 02: Fixing the oversell

Same setup as [Lab 01](01-oversell.md): product `id = 1`, starting `stock = 10`, threads released together by a latch, each ordering 1 unit. Stock is reset to 10 before every run.

Pass condition for every fix: `successes + finalStock == 10` on every run.

**Baseline (no protection):** successes 91–92, finalStock 0, **oversold 81–82**, about 190 ms.

> Run with `./gradlew test --tests OversellTest --rerun`. Without `--rerun`, Gradle reuses the last result when no code changed, and every "run" prints identical numbers.

## Step 1: Optimistic locking (`@Version`)

### Change

- `@Version private long version;` on `Product`. Hibernate now writes
  `UPDATE product SET stock = ?, version = version + 1 WHERE id = ? AND version = ?`.
  If another transaction committed first, the version no longer matches, 0 rows are updated, and Spring throws `ObjectOptimisticLockingFailureException`. The transaction rolls back.
- `RetryingOrderPlacer` calls `InventoryService.placeOrder` again on that exception, up to `maxAttempts` times, with 1–20 ms of random back-off. It must be a separate bean: a retry inside `InventoryService` would call itself without going through the Spring proxy, so it would not get a fresh transaction.

### Results (3 rounds each)

| Threads | Max attempts | successes | finalStock | oversold | Lock conflicts (gave up) | Out of stock | Attempts used by winners | Time |
|---|---|---|---|---|---|---|---|---|
| 100 | 1 | 10, 10, 10 | 0 | 0 | 66, 75, 80 | 24, 15, 10 | 10 | ~215 ms |
| 10 | 1 | 1, 2, 1 | 9, 8, 9 | 0 | 9, 8, 9 | 0 | 1–2 | ~12 ms |
| 10 | 3 | 8, 8, 8 | 2 | 0 | 2, 2, 2 | 0 | 18–19 | ~45 ms |
| 10 | 10 | 10, 10, 10 | 0 | 0 | 0 | 0 | 22–25 | ~60 ms |

### What happened

**The oversell is gone in every configuration.** `oversold = 0` on all 12 runs. A stale read can no longer turn into a write, because the version check makes the database reject it.

**100 threads, no retry: looks perfect, but most rejections are for the wrong reason.** All 10 units sold. Of the 90 rejected customers, 66–80 were told "conflict, try again", not "out of stock", many of them while stock was still available. It sold out only because there were 10 times more buyers than units, and later waves picked up what earlier losers left.

**10 threads, no retry: the real cost shows.** 10 buyers, 10 units, and only 1 or 2 sales. All 10 read `version = 0`, one commits, and the other 9 fail. Stock is left on the shelf while customers are turned away. No oversell, but also lost sales.

**Retries recover the sales.** With 3 attempts, 8 of 10 sold. With 10 attempts, all 10 sold. The winners needed 22–25 attempts in total for 10 sales, so roughly 1 in 2 transactions was wasted work: it read the row, did the check, tried to commit, and rolled back.

**Retries cost time.** 12 ms without retries, about 60 ms with up to 10, mostly back-off sleeps and repeated transactions.

### Lessons

1. **Optimistic locking detects the conflict; it does not resolve it.** Without a retry, `@Version` swaps overselling for refusing valid orders.
2. **"Conflict" is not "out of stock".** Count the reasons separately, otherwise the first table row looks like a clean pass.
3. **Retries need a limit and jitter.** Without jitter, the losers collide again on the next attempt. Without a limit, a hot product could make requests retry for a long time.
4. **The retry must wrap the transaction, not run inside it.** Each attempt needs a fresh transaction and a fresh read of the row.
5. **Good fit when conflicts are rare** (many products, few buyers each). Under heavy contention on one row, about half the work is thrown away. Step 2 (pessimistic locking) is the alternative for that case.

## Step 2: Pessimistic locking (`SELECT ... FOR UPDATE`)

### Change

- `ProductRepository.findByIdForUpdate` with `@Lock(LockModeType.PESSIMISTIC_WRITE)`. On PostgreSQL, Hibernate generates:
  ```sql
  select ... from product p1_0 where p1_0.id=? for no key update of p
  ```
  `FOR NO KEY UPDATE` is PostgreSQL's slightly weaker form of `FOR UPDATE`: it blocks other writers and other lockers of the row, but not inserts into tables with a foreign key to it. Since we never change the primary key, it gives the same protection here.
- `InventoryService.placeOrderWithLock` is `placeOrder` using that finder. No retry wrapper.
- `@Version` stays on `Product`. It never fires here, because only one transaction at a time can hold the row.

### Results (3 rounds, all 7 cases in one test run)

| Strategy | Threads | Max attempts | successes | finalStock | Lock conflicts | Out of stock | Attempts used by winners | Time |
|---|---|---|---|---|---|---|---|---|
| optimistic | 100 | 1 | 10 | 0 | 61–72 | 18–29 | 10 | 172–206 ms* |
| optimistic | 10 | 1 | 1 | 9 | 9 | 0 | 1 | 10–14 ms |
| optimistic | 10 | 3 | 7–9 | 1–3 | 1–3 | 0 | 14–18 | 39–50 ms |
| optimistic | 10 | 10 | 10 | 0 | 0 | 0 | 24–26 | 44–66 ms |
| optimistic | 100 | 10 | 10 | 0 | 0 | 90 | 10–12 | 64–81 ms |
| **pessimistic** | 10 | – | **10** | 0 | 0 | 0 | **10** | 61–72 ms |
| **pessimistic** | 100 | – | **10** | 0 | 0 | **90** | **10** | 91–107 ms |

\* This case always runs first, so its time includes JVM and connection-pool warm-up. Do not compare it directly with the others.

### What happened

**Pessimistic locking gives the ideal outcome with no retry code.** Every run: exactly 10 sold, and every other customer told "out of stock", which is the true reason. No conflicts, no wasted attempts.

**Why:** the first transaction to run `FOR UPDATE` gets the row lock. Everyone else's `SELECT` blocks until it commits, then reads the *new* stock. The read-modify-write gap from Lab 01 still exists, but no other transaction can get into it.

**The cost is waiting instead of retrying.** 10 buyers took about 65 ms because their transactions ran one after another. Optimistic with no retry took about 12 ms, but sold only 1 unit. Optimistic with 10 retries took a similar 45–65 ms for the same 10 sales, with 2.5 times as many transactions.

**At this scale the times are close.** The two approaches only separate clearly under conditions this test does not create: long transactions, many products, or slow networks. Do not draw strong performance conclusions from tens of milliseconds.

### Lessons

1. **Pessimistic locking prevents the conflict instead of detecting it.** Correct results and honest failure reasons, without retry logic.
2. **Waiting is the price.** Every request for the same product is processed one at a time. A slow transaction holding the lock, for example one calling a payment API, would make everyone behind it wait.
3. **It ties up connections while waiting.** A blocked transaction holds a database connection the whole time. See experiment 2 below.
4. **Choose by contention.** Rare conflicts (most products): optimistic is cheaper. Frequent conflicts on a hot row (a flash sale): pessimistic avoids the retry storm.

### Experiments (answered by reasoning, not measured)

These were not run, to keep the codebase simple. The answers come from how the locks work; treat the numbers as estimates.

1. **Make the transaction slow (`sleep(50)` after the stock check).**
   - *Pessimistic, 10 threads:* about 500 ms. The sleep happens while holding the row lock, so the 10 transactions run one after another (10 × 50 ms).
   - *Optimistic, 10 attempts:* also about 500 ms, because only one thread wins per round (10 rounds of ~50 ms).
   - *Which degrades worse:* optimistic. The wall time is similar, but it does about 55 attempts (10 + 9 + ... + 1) for 10 sales, and the unluckiest threads may run out of attempts. Pessimistic does exactly 10 and is predictable, but all of it is queued behind one lock.
2. **Pool of 2 with pessimistic locking.**
   - *Result:* still correct, 10 sold. *Time:* a bit higher.
   - *Who waits for what:* one transaction holds the lock and a connection. The second holds a connection and waits for the lock. The other threads wait for a free connection from Hikari, not for the lock.
   - *Risk:* with slow transactions, the connection wait can hit Hikari's 30 s `connectionTimeout`. There is no deadlock, because the lock holder already has its connection.
3. **Fail fast (`lock.timeout = 0`).**
   - *SQL:* Hibernate adds `nowait`, giving `... for no key update of p nowait`.
   - *Loser exception:* a `PessimisticLockingFailureException` (SQLSTATE `55P03`, lock not available).
   - *Compared with optimistic without retries:* the same shape of failure. Few sales, many "try again" errors while stock is still available. It is cheaper, because the loser fails before doing any work instead of rolling back at commit. A retry would be needed to recover the sales.
4. **Deadlock (A locks 1 then 2, B locks 2 then 1).**
   - *PostgreSQL:* each waits for the other. After `deadlock_timeout` (1 s by default) Postgres detects the cycle and aborts one transaction with SQLSTATE `40P01` (`deadlock detected`). The other continues.
   - *Prevention:* always lock rows in the same order, for example sort the product ids ascending before locking, or lock them in one query with `ORDER BY id FOR UPDATE`. Retrying the aborted transaction is the fallback.

## Step 3: Atomic conditional update

### Predictions

1. Correctness: for both 10 and 100 threads successes+finalStock will be 10 with correct values for successes(equal to starting quantity ), finalStock and oversold.
2. Failure reasons: assuming initial quantity as 10, for 10 threads: 0 out of stock, 0 lock or conflict errors. For 100 threads, same figures as other transactions simply wait till one db update is completed and will read only once the previous one has done updating
3. Locking: when 100 transactions hit the same row once, each one wait for existing transaction to complete.So unless there is a timeout, each transaction happens one after the other one at a time.Waiting transaction always read the commited value. Under read committed as well stock will be compared against quantity everytime against the new stock value from the previous committed transaction
4. Speed: should be faster than pessimist as there is no explicit lock and lock only exists on database side.The reason being there is no downstream operation here ideally so other threads do not simply wait and also no round trips from application to database. all waiting happens at db level only
5. yes, version check does fire for operations that are not part of current  atomic update and if the version is not update,the stale value can be picked
6. we can use findbyid only if placeOrderAtomic returns 0 result which means there is no record to update, not sure how to differentiate out of stock and no product found in this case as both will return 0 result.

### Prediction review (written before running, with the measured result added to row 4 afterwards; the Predictions above are left as originally written)

| # | What I predicted | What is actually correct | Verdict |
|---|---|---|---|
| 1 | Both thread counts: `successes + finalStock = 10`, successes equal to starting stock | Same, spelled out: 10 sold, `finalStock` 0, oversold 0 for both 10 and 100 threads | Right |
| 2 | 100 threads: "same figures" as 10 threads (0 out of stock, 0 conflicts) | 100 buyers, 10 units: **90 out of stock**, 0 conflicts. "0 out of stock" is true only for 10 threads. It also contradicts prediction 1 (10 successes means 90 failures) | Wrong for 100 threads |
| 3 | Transactions wait on the row, one at a time; waiters read the committed value and compare against it | Right. Mechanism: when the lock is released, Postgres re-evaluates `WHERE stock >= :qty` against the newly committed row version. The row lock is held until commit, not just until the UPDATE ends | Right, mechanism added |
| 4 | Faster than pessimistic because there are "no round trips" and no explicit lock | Likely a bit faster, but for a different reason. Lock duration: pessimistic locks at the start of the transaction, atomic locks only at the UPDATE statement, so the lock is held for less time. "No round trips" was wrong for the first draft (`findById` + UPDATE = 2 statements, same as pessimistic); it is true now that the existence check only runs when 0 rows are updated. At tens of ms the difference may be noise. **Result: not supported**, atomic was slower in the one run (see Results) | Wrong on the measured outcome; the lock-duration reasoning is untested |
| 5 | The version check fires for operations outside the atomic update, and a stale value can be picked if the version isn't updated | The check does **not** fire on the atomic path: `@Version` checking is Hibernate adding `AND version = ?` to its own entity UPDATE, and a bulk JPQL update bypasses it. `version=version+1` is there for *other* writers: an entity-path transaction that loaded version N would otherwise still match `version = N` after the atomic update and overwrite its stock change (a lost update) | Mixed up: the stale-value risk is real, but the check does not fire here |
| 6 | Use `findById` only when the update returns 0; unsure how to tell out of stock from no product | Correct approach: on 0 rows, check existence (`existsById`). If the product is missing, throw not-found; otherwise it is out of stock. Happy path stays one statement. A delete between the two statements is a footnote for this lab | Right, and now implemented |

### Change

- `ProductRepository.placeOrderAtomic`, a bulk update:
  ```java
  @Modifying
  @Query("update Product set stock=stock-:qty, version=version+1 where id=:id AND stock>=:qty")
  int placeOrderAtomic(Long id, int qty);
  ```
  The stock check and the decrement are one SQL statement. No `Product` is loaded, so the read-modify-write gap from Lab 01 does not exist.
- `InventoryService.placeOrderAtomic` is `@Transactional`, rejects `qty <= 0`, and checks the number of rows updated:
  - `1` means the order succeeded.
  - `0` means either no such product or not enough stock. Only then does it call `existsById` to tell them apart: `NoSuchElementException` if the product is missing, `OutOfStockException` otherwise. The happy path is a single statement. (When this lab ran, out of stock was an `IllegalArgumentException("Out of stock")`; M1-05 replaced it with `OutOfStockException` so "sold out" and conflicts could be counted separately.)
- No retry wrapper and no explicit lock.

### Results (one run per case)

| Strategy | Threads | Max attempts | successes | finalStock | oversold | Lock conflicts | Out of stock | Attempts used by winners | Time |
|---|---|---|---|---|---|---|---|---|---|
| atomic | 10 | 1 | 10 | 0 | 0 | 0 | 0 | 10 | 81 ms* |
| atomic | 100 | 1 | 10 | 0 | 0 | 0 | 90 | 10 | 200 ms |

\* This case ran first, so its time includes JVM and connection-pool warm-up.

**The times are not conclusive.** One round, one warm-up case, and tens of milliseconds. In this run atomic was slower than the pessimistic numbers from Step 2 (61-72 ms and 91-107 ms), so prediction 4 was not supported. The cause is not known. Candidates: warm-up, the extra `existsById` and exception cost for each of the 90 losers, and plain noise. The comparison needs several rounds in one run before it can be trusted. That run was planned for M1-07 and cut on 2026-12-07 (laptop timings against a Testcontainers database are too noisy to defend), so the speed question stays inconclusive.

### What happened

**Correct on every measure that matters.** 10 units sold, `finalStock` 0, oversold 0, at both 10 and 100 threads. All 90 rejections were "out of stock", the true reason. No conflict errors and no retries were needed.

**Why it is correct.** `UPDATE ... WHERE id = ? AND stock >= ?` takes a row lock on the first transaction to reach the row. Every other transaction's UPDATE waits for it. The lock is held until that transaction commits. When it is released, PostgreSQL under `READ COMMITTED` re-evaluates the `WHERE` condition against the newly committed row version, not the stale one. So each waiter checks `stock >= :qty` against the real current stock, and the 11th buyer's UPDATE matches 0 rows. The check and the write cannot be separated by another transaction, which is the gap that caused the oversell in Lab 01.

**Where the protection comes from.** The SQL, not the annotation. `@Transactional` is needed so the `@Modifying` query has a transaction to run in, but the single UPDATE would be atomic on its own.

### Prediction misses (see the review table above)

- **#2:** with 100 threads, 90 were rejected as out of stock. I predicted 0, which contradicted my own prediction 1.
- **#4:** I predicted atomic would be faster. It was slower in this run, and the reasons I gave ("no round trips") did not match my first draft, which still ran two statements.
- **#5:** I thought the `@Version` check fires on the atomic path. It does not, because the bulk update bypasses Hibernate's entity update. The version bump is for other writers.

### Lessons

1. **Move the check into the SQL.** `stock >= :qty` in the `WHERE` clause replaces the Java `if` and removes the read-modify-write gap. Locking and retries become unnecessary for this case.
2. **Use the number of rows updated as the result.** 0 rows means the condition was not met. It has two possible causes, so find out which only when you get 0, instead of paying for the lookup on every call.
3. **Bulk update vs entity update.** An entity update loads a `Product` and Hibernate writes it at flush time, which is where the gap appears. A bulk `@Modifying @Query` runs SQL directly and loads nothing.
4. **Why `@Modifying`.** Without it Spring Data treats `@Query` as a SELECT. With it, it calls `executeUpdate()` and returns the rows affected as an `int`.
5. **`@Modifying` needs a transaction.** Without an active transaction it throws `TransactionRequiredException`, hence `@Transactional` on the service method.
6. **The persistence context is bypassed (reasoned, not tested here).** A bulk update does not touch managed entities. If a transaction loads a `Product`, runs the bulk update and re-reads it, the entity may still show the old stock. `clearAutomatically = true` empties the context after the update, and `flushAutomatically = true` writes pending entity changes first so the clear does not lose them. Neither matters in `placeOrderAtomic`, because it loads no `Product`.
7. **`@Version` is not bumped by a bulk update.** Add `version=version+1` yourself. Otherwise an entity-path transaction that loaded version N still matches `version = N` and overwrites the new stock (a lost update).
8. **Pitfalls hit while drafting.** The condition must be `stock >= :qty`, not `>= 1`, or larger quantities oversell. JPQL uses entity and field names, not table names. Separate "not found" from "out of stock", as in the earlier steps.
9. **Limits of this approach.** It fits a single row and a simple condition. It does not fit logic that needs a loaded entity, or several rows that must change together (a multi-item order). That is where the locking approaches, or a combination, come back.

### Options and decision for M1-02

| Approach | Correctness | Failure reasons | Needs retry | Best for |
|---|---|---|---|---|
| Optimistic (`@Version`) | Yes, with retry | "Conflict" mixed with "out of stock" | Yes | Rare conflicts |
| Pessimistic (`FOR UPDATE`) | Yes | Honest | No | Hot row, logic between read and write |
| Atomic conditional update | Yes | Honest | No | Single-row check and decrement |

The final comparison and decision are for M1-07, made from the correctness and failure-behaviour numbers in Labs 01–03. The multi-round throughput measurement was cut.

## Interview version (3–4 sentences each)

**Optimistic vs pessimistic locking: when would you use each? (M1-03, M1-04)**

Optimistic locking assumes conflicts are rare: no lock while working, a version check at write time, and you pay on conflict with a retry. Pessimistic locking assumes conflicts are common: take the row lock up front and make other writers wait. I measured both: on a hot row with 10 buyers, optimistic without retry sold only 1–2 units and needed 24–26 attempts for 10 sales with retries; pessimistic sold all 10 with no retry code. So: `@Version` for ordinary entities edited rarely at once, locking or an atomic update for hot rows.

**How do you prevent overselling inventory under concurrent orders? (M1-02)**

I built and measured three fixes. Atomic conditional update: `UPDATE product SET stock = stock - :qty WHERE id = :id AND stock >= :qty`, and treat 0 rows updated as out of stock; it is one statement, with no read-modify-write gap and no lock or retry code. Pessimistic locking (`SELECT ... FOR UPDATE`) when there's logic between read and write on a hot row. Optimistic locking (`@Version` + retry) when conflicts are rare. For a single inventory counter I'd pick the atomic update.
