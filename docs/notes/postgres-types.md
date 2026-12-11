# Postgres column types: reminders

## BIGSERIAL vs BIGINT ... GENERATED AS IDENTITY
- `BIGSERIAL` is not a type. It is Postgres shorthand for `BIGINT NOT NULL DEFAULT nextval('<table>_id_seq')` plus a sequence owned by the column.
- `BIGINT GENERATED ALWAYS AS IDENTITY` is the SQL-standard way (Postgres 10+). The sequence belongs to the column, so permissions and drops are cleaner.
- `ALWAYS` rejects an insert that sets `id` by hand, unless it says `OVERRIDING SYSTEM VALUE`. `BY DEFAULT` accepts a hand-set id.
- Either way the column is a `BIGINT`. Use `BIGINT` over `INT` for ids: `INT` runs out at about 2.1 billion, and 4 extra bytes per row is cheap.
- Hibernate `@GeneratedValue(strategy = IDENTITY)` works with both: it leaves `id` out of the insert and reads the generated value back.
- In this repo: every table uses identity columns. V1 was switched from `BIGSERIAL` on 2026-12-11, before any shared database had run it (local database reset).

## VARCHAR(n) vs TEXT
- In Postgres both are stored the same way and perform the same. `VARCHAR(n)` is `TEXT` plus a length check; a smaller `n` saves nothing.
- `255` is a MySQL-era habit (and Hibernate's default `@Column` length). It means nothing in Postgres.
- Use `TEXT` unless a length limit is a real rule of the data. If it is, prefer `TEXT` + `CHECK (length(col) <= n)` or `VARCHAR(n)` with an `n` that matches the rule.
- In this repo: `product.name` (V1) and `cart.owner_sub` (V2) are `TEXT`. A `sub` is a UUID in Keycloak, but its format depends on the identity provider.

## TIMESTAMP vs TIMESTAMPTZ
- `TIMESTAMPTZ` stores an exact moment, as UTC. Input with an offset (`10:13+05:30`) is converted to UTC; output is shown in the session's time zone (`SET TIME ZONE ...`).
- The name misleads: `TIMESTAMPTZ` does not store a time zone. It converts at the edges.
- `TIMESTAMP` (without time zone) stores wall-clock digits only and drops any offset. It only means something if you know the writer's zone (laptop in +05:30 vs server or CI in UTC: 5.5 hours off, silently).
- Both are 8 bytes.
- `now()` returns `TIMESTAMPTZ` and is the transaction's start time, not the statement's.
- Java: `TIMESTAMPTZ` ↔ `Instant` (or `OffsetDateTime`); `TIMESTAMP` ↔ `LocalDateTime`.
- Rule: things that happened (`created_at`, `paid_at`, `shipped_at`) → `TIMESTAMPTZ` + `Instant`. A wall-clock rule ("opens 09:00 local") or a future local event → local time + a zone id (`Asia/Kolkata`). Birthdays → `DATE`.
- In this repo: `cart.created_at` is `TIMESTAMPTZ DEFAULT now()`, not mapped in the `Cart` entity. Map order timestamps as `Instant` from M2-03.
