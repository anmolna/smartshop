CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         VARCHAR(254) NOT NULL UNIQUE,
    name          VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100),
    google_sub    VARCHAR(255) UNIQUE,
    role          VARCHAR(20)  NOT NULL,
    token_version INT          NOT NULL DEFAULT 0,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE TABLE audit_log (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    actor_id   BIGINT REFERENCES users (id),
    action     VARCHAR(50)  NOT NULL,
    target     VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE TABLE products (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        VARCHAR(200)  NOT NULL,
    description VARCHAR(1000) NOT NULL,
    category    VARCHAR(50)   NOT NULL,
    brand       VARCHAR(50)   NOT NULL,
    price       NUMERIC(10,2) NOT NULL CHECK (price > 0),
    stock       INT           NOT NULL CHECK (stock >= 0)
);
CREATE INDEX idx_products_category ON products (category);
CREATE TABLE cart_items (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT NOT NULL REFERENCES users (id),
    product_id BIGINT NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    quantity   INT    NOT NULL CHECK (quantity > 0),
    UNIQUE (user_id, product_id)
);
CREATE TABLE orders (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    BIGINT        NOT NULL REFERENCES users (id),
    total      NUMERIC(12,2) NOT NULL,
    status     VARCHAR(20)   NOT NULL,
    address    VARCHAR(500)  NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE TABLE order_items (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id     BIGINT        NOT NULL REFERENCES orders (id),
    product_id   BIGINT        NOT NULL,
    product_name VARCHAR(200)  NOT NULL,
    price        NUMERIC(10,2) NOT NULL,
    quantity     INT           NOT NULL
);
