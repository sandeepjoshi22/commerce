-- M2-03: an order placed from the caller's cart.
-- Table is `orders`, not `order`: ORDER is a reserved word in SQL.
-- Types: identity instead of BIGSERIAL, TEXT instead of VARCHAR(255); see docs/notes/postgres-types.md.
CREATE TABLE orders (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_sub  TEXT           NOT NULL,
    status     TEXT           NOT NULL CHECK (status IN ('PLACED', 'PAID', 'CANCELLED')),
    total      NUMERIC(12, 2) NOT NULL CHECK (total >= 0),
    created_at TIMESTAMPTZ    NOT NULL DEFAULT now()
);

-- GET /orders (M2-06) lists the caller's orders, newest first.
CREATE INDEX ix_orders_owner_sub_created_at ON orders (owner_sub, created_at DESC);

-- One line per product. Name and price are copied at checkout (snapshot), so later
-- product edits do not change a placed order. product_id keeps the link for reporting.
CREATE TABLE order_line (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id     BIGINT         NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id   BIGINT         NOT NULL REFERENCES product (id),
    product_name TEXT           NOT NULL,
    unit_price   NUMERIC(12, 2) NOT NULL CHECK (unit_price >= 0),
    quantity     INTEGER        NOT NULL CHECK (quantity > 0),
    CONSTRAINT uq_order_line_order_product UNIQUE (order_id, product_id)
);
