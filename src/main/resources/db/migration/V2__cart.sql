-- M2-02: one cart per user, created lazily on the first write.
-- owner_sub is the Keycloak token's `sub` claim (stable; preferred_username can change).
-- Users live in Keycloak, so there is no users table to reference.
-- Types: identity instead of BIGSERIAL, TEXT instead of VARCHAR(255); see docs/notes/postgres-types.md.
CREATE TABLE cart (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    owner_sub  TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_cart_owner_sub UNIQUE (owner_sub)
);

-- One row per product in a cart. No price: the order snapshots prices at checkout (M2-03).
CREATE TABLE cart_item (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cart_id    BIGINT  NOT NULL REFERENCES cart (id) ON DELETE CASCADE,
    product_id BIGINT  NOT NULL REFERENCES product (id),
    quantity   INTEGER NOT NULL CHECK (quantity > 0),
    CONSTRAINT uq_cart_item_cart_product UNIQUE (cart_id, product_id)
);
