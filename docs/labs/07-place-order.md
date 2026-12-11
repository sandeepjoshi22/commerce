# 07 — `POST /orders` from the cart

> 2026-12-11. `placeOrder` written by hand (reviewed in three rounds). Schema, entities, DTOs, controller, tests,
> Concepts, Result, Answer sheet and Interview version written by Claude Code on request. Mock interview done in the session.

## Question
How do you turn a cart into an order so that stock is decremented for every item or for none,
concurrent orders can't deadlock, and the order keeps the price that was paid?

## Design (from ADR-001, Lab 05)

```
POST /orders   (owner = JWT sub)
┌──────────────── one transaction ────────────────┐
│ load the caller's cart items, sort by product id
│ for each item:
│     UPDATE product SET stock = stock - qty
│     WHERE id = ? AND stock >= qty
│        1 row  → order.addLine(id, name, price, qty)
│        0 rows → throw → everything rolls back
│ save(order)  → INSERT orders + INSERT order_line ×N
│ empty the cart
└──────────────────── COMMIT ─────────────────────┘
→ 201 Created, Location: /orders/{id}
```

- **All or nothing** comes from the transaction, not from the atomic UPDATE. The UPDATE stops oversell on one row; the transaction undoes items 1–2 when item 3 fails.
- **Ascending product id** gives every transaction the same lock order, so two orders with overlapping items wait for each other instead of deadlocking (`40P01`).
- **Price snapshot:** each line copies name and price at checkout; later product edits don't change a placed order.

## Prediction (written before running)
Answers given in the session, 2026-12-11, copied as written:

1. if not handled properly, partial failure can lead to stale stock for items 1 and 2 (reduced stock value without the order being processed successfully); for this an atomic update works great as if any row hits zero, the previous changes are rolled back and no stale values exist
2. this is the case of two transactions getting locked by waiting for each other, postgres handles it by timing out the later request and the second request will need to try again
3. with sort, order b will wait once it sees other order already acquiring the lock on a row that it wants to acquire
4. alice will see the price she saw during placing the order. so any price change after the order has been placed wont reflect in alice already placed order

## Result
`OrderApiTest` (6) and `OrderConcurrencyTest` (2) green; 37 tests in the suite (2026-12-11). Tests written by Claude Code from the cases chosen in the session; `placeOrder` written by hand.

| Test | What it proves | Result |
|---|---|---|
| A1 happy path | 201 + `Location`, lines sorted by product id, total 299.97, stock 8 / 9, 1 order + 2 lines, cart empty | ✓ |
| A2 one item short (monitor ×5, stock 3) | 409; keyboard and mouse were already decremented but are back at 10; no order, no lines; cart still has 3 items | ✓ |
| A3 / A4 no cart, empty cart | 409, no order | ✓ |
| A6 two users | only Alice's items ordered, `owner_sub` = Alice, Bob's cart and stock untouched | ✓ |
| B1 price snapshot | admin sets keyboard to 59.99 after checkout; the line still says 49.99, total 99.98 | ✓ |
| C1 double submit (2 threads, same user, 20 rounds) | 1 order every round, stock 8 every round, 20 × ok + 20 × 409 | ✓ |
| C2 overlapping carts in opposite add order (20 rounds) | 2 orders every round, 40 × ok | ✓ |

**Removal check** (each protection taken out temporarily, then restored):

| Protection removed | Test | Result |
|---|---|---|
| Sort by product id | C2 | **20 of 20 rounds deadlocked**: one order per round, `CannotAcquireLockException` ×20 (Postgres `deadlock detected`, `40P01`: "Process 71 waits for ShareLock on transaction 753; blocked by process 70. Process 70 waits for ShareLock on transaction 754; blocked by process 71.") |
| Cart row lock | C1 | **2 orders in 20 of 20 rounds**, keyboard stock 6 instead of 8 (4 units gone for one cart), 40 × ok |

So both protections are load-bearing, and the race windows are not rare: without them the failure happened on every round.

**Lock detail:** `@Lock(PESSIMISTIC_WRITE)` is sent to Postgres as `FOR NO KEY UPDATE`, not `FOR UPDATE`. It blocks a second checkout but not a `cart_item` insert (the FK check takes `FOR KEY SHARE`, which only conflicts with `FOR UPDATE`).

**Known gaps (accepted):**
- Quantity changed in another tab at the same moment as checkout: the same cart row is deleted by id, so the order has the old quantity and the new one is gone. A newly added item survives (only ordered ids are deleted).
- Name and price are read before the product row is locked: the order records the price the customer saw a moment before checkout.
- Products load lazily, one SELECT per cart item (N+1, M2-06).

## Concepts

### 1. Sealed `OrderStatus` and its converter

**The problem:** an order is always exactly one of a few states. We want Java to know the list is complete, so it can warn us when we forget one.

```java
public sealed interface OrderStatus permits OrderStatus.Placed, OrderStatus.Paid, OrderStatus.Cancelled {
    Placed PLACED = new Placed();          // shared ready-made objects (interface fields are public static final)
    Paid PAID = new Paid();
    Cancelled CANCELLED = new Cancelled();

    String code();                          // every status promises its text code

    record Placed() implements OrderStatus { public String code() { return "PLACED"; } }
    record Paid() implements OrderStatus { public String code() { return "PAID"; } }
    record Cancelled() implements OrderStatus { public String code() { return "CANCELLED"; } }

    static OrderStatus fromCode(String code) { ... }   // "PAID" → PAID
}
```

| Part | Meaning |
|---|---|
| `sealed` | closed: only the classes named in `permits` may implement it |
| `permits Placed, Paid, Cancelled` | the complete list; `class Shipped implements OrderStatus` doesn't compile |
| `record Placed()` | a tiny class with no fields (yet) |
| `OrderStatus.PLACED.code()` | `"PLACED"` |

**Why it's useful:** the compiler knows every case, so a `switch` needs no `default`:

```java
switch (order.getStatus()) {
    case OrderStatus.Placed p    -> ...;
    case OrderStatus.Paid p      -> ...;
    case OrderStatus.Cancelled c -> ...;
}
```

Add `Refunded` to `permits` and every such `switch` stops compiling until it handles it. With an open interface and a `default`, the new state would slip through silently.

**Enum vs sealed:**

| | Enum | Sealed interface + records |
|---|---|---|
| Fixed list of cases | ✓ | ✓ |
| Exhaustive `switch`, no `default` | ✓ | ✓ |
| Different data per case (`Paid(paymentId, paidAt)`, `Cancelled(reason)`) | ✗ | ✓ |
| Stored in DB | built-in support | needs a converter |

For this card an enum would do the same job; sealed pays off in M3 when a state carries its own data.

**The converter:** Hibernate knows how to store `String`, `int`, `BigDecimal`, `Instant` and enums, but not a type we invented. `OrderStatusConverter implements AttributeConverter<OrderStatus, String>` translates both ways:

```
   Java world                            Database
OrderStatus.PLACED  ── convertToDatabaseColumn → status.code() ──▶  'PLACED' (TEXT)
OrderStatus.PLACED  ◀── convertToEntityAttribute → fromCode() ────  'PLACED'
```

Hibernate calls it on every save and load; `@Converter(autoApply = true)` applies it to every `OrderStatus` field (the extra `@Convert` on the field was redundant and removed). Java code only ever sees the three real statuses, never a typo like `"PLACD"`; the `CHECK` constraint in V3 guards the database side.

### 2. `Instant`, not `LocalDateTime`, for `created_at`

```
Instant        = a point on the global timeline     2026-12-11T12:00:00Z  (same moment everywhere)
LocalDateTime  = date + wall clock, no zone          2026-12-11T17:30:00   (17:30 where?)
```

What goes wrong with `LocalDateTime`:
- **The server's timezone leaks into the data.** The same moment is saved as `17:30` on a laptop in IST and `12:00` in a UTC container; rows from both are 5½ hours out of order.
- **Daylight saving makes values ambiguous.** When the clocks go back, a time like 01:30 happens twice; an `Instant` never repeats.

| Postgres | Stores | Java partner |
|---|---|---|
| `TIMESTAMPTZ` | a moment (kept in UTC) | `Instant` |
| `TIMESTAMP` | a wall-clock reading | `LocalDateTime` |

V3 uses `created_at TIMESTAMPTZ DEFAULT now()`, filled by `@CreationTimestamp(source = DB)`. **Rule:** store and pass moments as `Instant`; convert to local time only for display (`createdAt.atZone(ZoneId.of("Asia/Kolkata"))`). `LocalDateTime` is right only when there is truly no zone: "the store opens at 09:00". See also `docs/notes/postgres-types.md`.

### 3. Why `Order` owns its lines but `Cart` doesn't own its items

Same table shape (`order_line.order_id → orders`, `cart_item.cart_id → cart`); different Java mapping:

```
Order                                    Cart
 └─ @OneToMany List<OrderLine> lines      (no list of items)
      cascade = ALL                     CartItem
                                         └─ @ManyToOne Cart cart
save(order) → lines saved with it       each item written on its own by a query
```

| | Order + lines | Cart + items |
|---|---|---|
| Written | once, all lines together, at checkout | many times, one item per request |
| After that | never changes (snapshot) | changes until checkout |
| Concurrent writes? | no | yes: two tabs, double clicks, retries |
| Rule across all rows? | yes: `total` = sum of lines | no stored total |

A `List<CartItem>` on `Cart` would invite read-modify-write on the whole cart (the M1-01 pattern):

```
Tab 1: load [keyboard ×1], add mouse     → save [keyboard ×1, mouse ×1]
Tab 2: load [keyboard ×1], keyboard ×3   → save [keyboard ×3]   ← built on a stale copy
```

Instead each cart change is one atomic statement guarded by the unique `(cart_id, product_id)`: `INSERT ... ON CONFLICT DO UPDATE` or a scoped `DELETE`.

**General rule (aggregate, from DDD):** put the child list in the parent when they're written together and the parent enforces a rule across them; write children directly when they change one at a time and concurrently.

> Order and its lines are one aggregate: created together in one transaction, never changed afterwards, and the order keeps its total consistent with its lines, so lines are a cascaded collection. Cart items change one at a time and concurrently; a collection would mean read-modify-write on the whole cart, so each change is a single atomic upsert or delete guarded by a unique constraint.

### 4. Why `OrderLine.productId` is a plain column, not `@ManyToOne`

```
OrderLine
  product_id   = 1           ← "which product was this"
  product_name = "Keyboard"  ← copied at checkout
  unit_price   = 49.99       ← copied at checkout
  quantity     = 2
```

The line never needs the live product, so a navigable link adds only risk:
1. **Wrong price:** `line.getProduct().getPrice()` compiles and returns today's price, not what was paid. With a plain id there's nothing to navigate to.
2. **N+1:** touching a lazy `product` while listing orders runs one `SELECT product` per line (M2-06).
3. **Coupling:** with only an id, the `order` package doesn't depend on the `Product` entity. DDD guideline: refer to another aggregate by id, not by object reference.

The database foreign key (`product_id REFERENCES product (id)`) still enforces integrity.

| | `CartItem → Product` | `OrderLine → Product` |
|---|---|---|
| Needs the live product? | yes (name, current price at checkout) | no (own copy) |
| Mapping | `@ManyToOne` | plain `Long productId` + DB FK |

Need product data for lines anyway (a "buy again" link)? Fetch it on purpose: `productRepository.findAllById(ids)`, once.

> Order lines snapshot the product's name and price, so they refer to the product only by id. The FK still guards integrity, but there's no navigable link that could tempt code into reading today's price instead of the price paid, and the order aggregate stays independent of the product entity.

## Answer sheet (revise this, not the code)

**Map**
```
product    (id, name, price, stock, version)                  ← oversell, lock order
cart       (id, owner_sub UNIQUE)                               ← double submit: lock this row
cart_item  (cart_id, product_id, qty; UNIQUE cart+product)     ← read, then deleted by id
orders     (id, owner_sub, status, total, created_at)
order_line (order_id, product_id FK, name, unit_price, qty)    ← snapshot
```

**Flow** (one transaction)
1. Lock the caller's cart row (owner from the JWT `sub`).
2. Read the cart items; none → 409.
3. Sort by product id.
4. For each: atomic `UPDATE ... WHERE stock >= qty`; 0 rows → 409, roll back everything; else add a line with the name and price copied.
5. Save the order (lines cascade), delete the ordered cart items by id → 201.

**Risks**

| Risk | What breaks | Fix | Proof |
|---|---|---|---|
| Two buyers, last unit | oversell | atomic conditional UPDATE; 0 rows = out of stock | M1-02: 0 oversold at 100 threads |
| One item short | stock gone with no order | one transaction, rollback on any failure | A2: stock back to 10, no order |
| Overlapping carts | deadlock (`40P01`) | lock product rows in ascending id | C2: 20/20 deadlocked without the sort, 0 with |
| Double click | 2 orders, stock taken twice (atomic UPDATE doesn't stop it: there's enough stock) | lock the cart row first; the 2nd sees an empty cart → 409 | C1: 20/20 double orders without the lock, 0 with |

**Limits:** a quantity change from a 2nd tab can race; the price is read just before the row lock; N+1 product loads (M2-06); a client retry after a timeout creates a new order (M2-05 `Idempotency-Key`).

**Templates:** open question → Map, Flow, Risks, Limits (~80 s). Focused question → Problem, Break, Fix, Proof, Trade-off (~30 s). Stuck → what's shared, what's the gap, what closes it, what does the loser see?

## Interview version (3–4 sentences)
*Written by Claude Code on request after the mock interview; say it out loud before relying on it.*

Checkout runs in one transaction that first locks the user's cart row, so a double click waits and then finds an empty cart instead of placing a second order. Stock is decremented per item with a conditional `UPDATE ... WHERE stock >= qty`, in ascending product id order so two overlapping orders queue instead of deadlocking, and any 0-row update rolls back the whole order. Each order line snapshots the product's name and price, so a later price change never touches a placed order. I proved both locks matter by removing each one: without the sort 20 of 20 rounds deadlocked, and without the cart lock 20 of 20 rounds placed duplicate orders.
