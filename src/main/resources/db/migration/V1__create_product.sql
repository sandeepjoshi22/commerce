-- Types: identity instead of BIGSERIAL, TEXT instead of VARCHAR(255); see docs/notes/postgres-types.md.
CREATE TABLE product (
    id      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name    TEXT           NOT NULL,
    price   NUMERIC(12, 2) NOT NULL,
    stock   INTEGER        NOT NULL CHECK (stock >= 0),
    version BIGINT         NOT NULL DEFAULT 0
);

INSERT INTO product (name, price, stock) VALUES
    ('Keyboard', 49.99, 10),
    ('Mouse',    19.99, 10),
    ('Monitor', 199.99, 10);
