CREATE TABLE payments (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id             BIGINT        NOT NULL REFERENCES users (id),
    razorpay_order_id   VARCHAR(64)   NOT NULL UNIQUE,
    razorpay_payment_id VARCHAR(64)   UNIQUE,
    amount              NUMERIC(12,2) NOT NULL,
    address             VARCHAR(500)  NOT NULL,
    order_id            BIGINT REFERENCES orders (id),
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now()
);
