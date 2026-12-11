-- M2-02: one cart per user, created lazily on the first write.
-- owner_sub is the Keycloak token's `sub` claim (stable; preferred_username can change).
-- Users live in Keycloak, so there is no users table to reference.
CREATE TABLE cart (
    id         BIGSERIAL PRIMARY KEY,
    owner_sub  VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_cart_owner_sub UNIQUE (owner_sub)
);

-- One row per product in a cart. No price: the order snapshots prices at checkout (M2-03).
CREATE TABLE cart_item (
    id         BIGSERIAL PRIMARY KEY,
    cart_id    BIGINT  NOT NULL REFERENCES cart (id) ON DELETE CASCADE,
    product_id BIGINT  NOT NULL REFERENCES product (id),
    quantity   INTEGER NOT NULL CHECK (quantity > 0),
    CONSTRAINT uq_cart_item_cart_product UNIQUE (cart_id, product_id)
);
