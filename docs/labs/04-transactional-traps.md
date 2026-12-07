# Lab 04: @Transactional traps

## Question

When does `@Transactional` silently do nothing, and what is in the table afterwards?

## Prediction

Write these BEFORE reading anything or running any code. For each trap:
1. Does a transaction actually start?
2. After the exception, is the row in the table or not?
3. Why? (proxy, exception type, propagation)

### Trap 1: Self-invocation
A public method with no annotation calls `this.save()`. `save()` is `@Transactional`, inserts a row, then throws a `RuntimeException`.
- Tx active? No, 
- Row kept? No
- Why? As the call doesnt go through transaction proxy

### Trap 2: Private vs package-private
A `@Transactional` private method, and a `@Transactional` package-private method called from the test.
- Private: tx active? Why? transaction is not active, i guess because proxy doesnt work on private methods. Do not know the real reason
- Package-private: tx active? Why? Probably yes, do not know why

### Trap 3: Checked exception
Insert a row, then throw a checked `Exception`.
- Plain `@Transactional`: cannot recall. It rolls back in one configuration but doesnt it other. Which one is what, cannot recall this
- With `rollbackFor = Exception.class`: tx active? Row kept? Why?

### Trap 4: REQUIRES_NEW
Outer `@Transactional` inserts an "order" and calls an inner `REQUIRES_NEW` method on a different bean that inserts an "audit" row. Then the outer method throws.
- Order row kept? probably no
- Audit row kept? yes
- Why? (what happens to the outer transaction and its connection while the inner one runs?) no idea

### Trap 5 (bonus): Swallowed exception in REQUIRED
Inner method is `REQUIRED` and throws. The outer method catches it and carries on.
- What happens at commit? no idea
- Why? no idea

> The predictions above were written before I had studied the topic. They are compared with the results at the end of the Why section.

## Experiment

`TransactionalTrapsTest`, with two test-only beans: `TrapService` (outer methods) and `TrapAuditService` (inner methods for traps 4 and 5). Spring Boot 4.1.2, PostgreSQL 17 in Testcontainers. Run on 2026-12-07, 10 tests, all passing.

- Both beans are registered with `@Import`, so each gets a real Spring proxy. They are package-private classes in the test's package, which trap 2b needs.
- Rows go to a test-only table `trap_log(id, label)`, created and truncated in `@BeforeEach` with `JdbcTemplate`. The Flyway schema is untouched.
- **The test class is not `@Transactional`.** With it, the test framework would wrap every test in its own transaction and roll it back, so every method would report an active transaction and no row would ever really commit.
- **`@Transactional` is not on the bean classes**, only on individual methods. A class-level annotation would give every method a transaction and hide traps 1 and 2.
- Every trap method does the same three things in one method: record `TransactionSynchronizationManager.isActualTransactionActive()`, insert a row, throw. Without the throw, the row count proves nothing: one insert followed by a normal return leaves one row with or without a transaction.
- A method that throws cannot return what it saw, so it stores it on the bean. The test reads it through a method (`lastTxActive()`), not the field: the test holds the proxy, which is a separate object whose own copy of the field is never set. The value is a `Boolean` starting at `null`, so a recording that never happened fails the test instead of passing as `false`.
- Traps 4 and 5 also record `select txid_current()` in the outer and inner method, to tell one shared transaction from two separate ones.
- "Row kept" is counted from the test after the call, outside any transaction, so it sees only committed rows.

> Run with `./gradlew test --tests TransactionalTrapsTest --rerun`.

## Result

| Trap | How it is called | Tx active? | Row kept? | Why |
|------|------------------|------------|-----------|-----|
| 1 Self-invocation | Public method with no annotation calls the `@Transactional` method through `this` | No | **Yes** (1 row) | The call never passed the proxy |
| 1 control | The same `@Transactional` method, called directly from the test | Yes | No (0 rows) | The call passed the proxy; `RuntimeException` rolls back |
| 2a Private | Public wrapper calls a private `@Transactional` method | No | **Yes** (1 row) | The proxy cannot override a private method |
| 2b Package-private | Called directly from the test | Yes | No (0 rows) | The proxy can override it; Spring 6+ honours it |
| 3a Checked, plain | Called directly, throws `IOException` | Yes | **Yes** (1 row) | Checked exceptions commit by default |
| 3b Checked, `rollbackFor = Exception.class` | Called directly, throws `IOException` | Yes | No (0 rows) | `rollbackFor` makes it a rollback trigger |
| 4 `REQUIRES_NEW` on another bean | Outer inserts order, inner inserts audit, outer throws | Yes, two transactions (different ids) | Order: no. **Audit: yes** | The inner transaction committed before the outer one threw |
| 4 control: `REQUIRES_NEW` on the same bean | Same shape, inner called through `this` | Yes, one transaction (same id) | Order: no. Audit: no | `REQUIRES_NEW` was never read, so both shared the outer transaction |
| 5 Swallowed exception in `REQUIRED` | Inner throws, outer catches and returns normally | Yes, one transaction (same id) | Order: no. Audit: no | Marked rollback-only; caller gets `UnexpectedRollbackException` |

## Why

**`@Transactional` is done by a proxy, not by the method.** Spring wraps the bean in a proxy, one per bean. An outside call goes to the proxy, which opens the transaction, calls the real method, and then commits or rolls back. So every result above comes down to two questions: did the call pass the proxy, and if it did, how did the proxy end the transaction?

**Trap 1: `this.method()` skips the proxy.** `this` is the real object, not the proxy. The outer method had no annotation, so the proxy opened nothing when the call came in, and the inner call never reached it. With no transaction, the connection is in autocommit: the insert was saved the moment it ran, and the exception thrown afterwards had nothing to undo. That is why the row stayed. The control shows the annotation itself works: the same method called from outside had a transaction and left 0 rows.

**Trap 2: the proxy is a subclass.** It can only intercept methods it can override. It cannot override a private method, so that annotation is ignored. It can override a package-private one, because the proxy class is generated in the same package, and since Spring 6 such methods are transactional (before that, only public ones were).

**Trap 3: the proxy decides by exception type.** A transaction was active in both cases. By default only `RuntimeException` and `Error` trigger a rollback; a checked exception makes the proxy **commit** and then rethrow. So in 3a the caller received an `IOException` and the row was committed anyway. `rollbackFor = Exception.class` changes that rule, and 3b left 0 rows.

**Trap 4: `REQUIRES_NEW` is a separate transaction.** The different transaction ids confirm it. The outer transaction is paused while the inner one runs and commits on its own, so the audit row was already saved when the outer method threw. Only the order was rolled back. The control shows this depends on the call passing a proxy: with the inner method on the same bean, `REQUIRES_NEW` was ignored, both methods reported the same transaction id, and the audit row was rolled back with the order. In that case a transaction *is* active inside the inner method, so an "is a transaction active" check does not catch it; the transaction ids do.

**Trap 5: a shared transaction cannot be un-marked.** `REQUIRED` joins the caller's transaction, and the same transaction id in both methods confirms there was only one. When the exception left the inner method, the inner bean's proxy could not roll back a transaction it had not started, so it marked it rollback-only. The outer method caught the exception and ran to its last line, but catching does not clear the mark. When the outer proxy tried to commit, it rolled back instead and threw `UnexpectedRollbackException`. The exception came from the proxy's commit, not from the method's code, and both rows were lost.

### Limits of this experiment

- **2a does not isolate "private".** A private method can only be reached from inside the class, so the test calls it through a wrapper and it is also a self-invocation. Trap 1 alone would give the same result. The evidence for the visibility rule is 2b working, not 2a failing.
- **Two connections in trap 4 were not measured.** Different transaction ids show two transactions. That the paused outer transaction keeps its connection while the inner one takes a second is from the theory, not from this run. It would need `select pg_backend_pid()` in both methods. The consequence (pool exhaustion under load) is for M3.
- **`txid_current()` alone is ambiguous.** With no transaction, every call returns a new id, so "different ids" can mean two transactions or none. It was only used together with the active-transaction check.
- Single-threaded, one run. These are deterministic behaviours, not timing-dependent ones.

### Predictions vs result

| Trap | Predicted | Actual |
|------|-----------|--------|
| 1 Tx active | No | No. Correct |
| 1 Row kept | No | **Yes. Wrong:** no transaction means autocommit, not "nothing saved" |
| 2a Private | No transaction | Correct. The reason is that a subclass proxy cannot override a private method |
| 2b Package-private | Probably yes | Correct. The proxy is generated in the same package, and Spring 6+ honours it |
| 3 Checked exception | Could not recall which way round | Plain commits; `rollbackFor` rolls back |
| 4 Order / audit | Order gone, audit kept | Correct. The missing reason: two separate transactions, the inner one commits first |
| 5 | No idea | `UnexpectedRollbackException`, everything rolled back |

## Interview version (3–4 sentences)

30-second answer to "Why might `@Transactional` silently do nothing?"

`@Transactional` is applied by a proxy that Spring puts in front of the bean, so it only works when the call comes in from outside through that proxy. A call through `this` inside the same class, or a private method, never reaches the proxy, so there is no transaction and each statement autocommits; in my lab the insert was still in the table after the exception. Even when a transaction does start, it can end in a way you don't expect: a checked exception commits by default unless you set `rollbackFor`, and catching an exception from an inner `REQUIRED` method still fails the commit with `UnexpectedRollbackException`, because the shared transaction was already marked rollback-only. To find it, I check whether a transaction is really active inside the method and compare transaction ids, and I keep `@Transactional` off the test itself, because the test's own transaction would hide all of this.
