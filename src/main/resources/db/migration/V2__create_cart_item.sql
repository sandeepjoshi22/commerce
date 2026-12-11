-- One row per (user, product) in the user's cart. user_id is the Keycloak token's `sub`;
-- users live in Keycloak, so there is no users table to reference.
CREATE TABLE cart_item (
    id         BIGSERIAL PRIMARY KEY,
    user_id    VARCHAR(64) NOT NULL,
    product_id BIGINT      NOT NULL REFERENCES product (id),
    quantity   INTEGER     NOT NULL CHECK (quantity > 0),
    CONSTRAINT uq_cart_item_user_product UNIQUE (user_id, product_id)
);
