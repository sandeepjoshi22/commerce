# M2-02 — Product & cart CRUD (card note)

> Generated and simplified card, no lab note. Moved here from `CARDS.md` on 2026-12-11 to keep the card list short.

## What was built
- `GET /products` (paged, max 50), `GET /products/{id}`, `POST` / `PUT /admin/products` (PUT changes name and price only).
- `GET /cart`, `PUT` / `DELETE /cart/items/{productId}`.
- `V2__cart.sql`: `cart` (unique `owner_sub`) + `cart_item` (unique `cart_id, product_id`).
- Owner = JWT `sub`. The cart is created with HQL `insert ... on conflict do nothing`, the quantity is set with an HQL upsert, delete is JPQL scoped to the owner's cart.
- 400 / 404 / 409 (advisory stock check) before any write.

## Result
29 tests green. `GET /cart` with 3 items runs 1 items query + 3 product selects (N+1 baseline for M2-06).

## Revision follow-up (2026-12-11)
- V1 and V2 switched to `BIGINT GENERATED ALWAYS AS IDENTITY` and `TEXT` (V1 edited in place, local database reset); reminders in `docs/notes/postgres-types.md` (identity vs `BIGSERIAL`, `TEXT` vs `VARCHAR`, `TIMESTAMPTZ` vs `TIMESTAMP`).
- Discussed: `ON DELETE CASCADE` vs the default on `product_id`, unmapped `created_at` (used in M2-03: `TIMESTAMPTZ DEFAULT now()` + `@CreationTimestamp Instant`), lazy `@ManyToOne`.
- Schema from memory and the flows / race conditions revised by hand on a whiteboard (not reviewed in the session).

## Interview version
*Written by Claude Code on request; not yet said out loud.*

The cart owner always comes from the verified JWT's `sub`, never from a path or body, so nobody can reach another user's cart by editing a request, and `sub` stays stable when a username changes. Setting a quantity is one upsert on the unique `(cart_id, product_id)`, and the cart itself is created with insert-on-conflict-do-nothing, so a repeated PUT or two racing first requests still leave one cart and one row, with no read-then-write gap. The cart stores only product id and quantity: the price is snapshotted into the order at checkout, and the stock check on add is only advisory, because the real guarantee is the atomic conditional UPDATE when the order is placed. Reads are read-only transactions returning DTOs, and `GET /cart` keeps plain lazy loading on purpose as the baseline for the N+1 card.
