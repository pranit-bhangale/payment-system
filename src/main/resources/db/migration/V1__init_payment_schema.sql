-- Normalized schema: strict UUID primary key on every table, 1NF/3NF, business data only.

CREATE TABLE gateway_configs (
    id           UUID PRIMARY KEY,
    gateway_type VARCHAR(32) NOT NULL,
    enabled      BOOLEAN NOT NULL DEFAULT TRUE,
    priority     INT NOT NULL DEFAULT 100,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_gateway_configs_type UNIQUE (gateway_type)
);

-- 1NF normalization: replaces comma-separated supported_currencies column
CREATE TABLE gateway_supported_currencies (
    id                UUID PRIMARY KEY,
    gateway_config_id UUID NOT NULL REFERENCES gateway_configs (id) ON DELETE CASCADE,
    currency_code     CHAR(3) NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_gateway_currency UNIQUE (gateway_config_id, currency_code)
);

CREATE INDEX idx_gateway_currencies_code ON gateway_supported_currencies (currency_code);

CREATE TABLE payments (
    id                  UUID PRIMARY KEY,
    merchant_order_id   VARCHAR(128) NOT NULL,
    amount_minor        BIGINT NOT NULL CHECK (amount_minor > 0),
    currency            CHAR(3) NOT NULL,
    country             CHAR(2),
    tenant_id           VARCHAR(64),
    gateway_type        VARCHAR(32) NOT NULL,
    external_order_id   VARCHAR(128),
    external_payment_id VARCHAR(128),
    status              VARCHAR(32) NOT NULL,
    failure_code        VARCHAR(64),
    failure_message     TEXT,
    version             BIGINT NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_payments_external_payment_id UNIQUE (external_payment_id)
);

CREATE INDEX idx_payments_merchant_order_id ON payments (merchant_order_id);
CREATE INDEX idx_payments_external_order_id ON payments (external_order_id);
CREATE INDEX idx_payments_status ON payments (status);

CREATE TABLE payment_attempts (
    id                UUID PRIMARY KEY,
    payment_id        UUID NOT NULL REFERENCES payments (id),
    gateway_type      VARCHAR(32) NOT NULL,
    external_order_id VARCHAR(128),
    status            VARCHAR(32) NOT NULL,
    failure_code      VARCHAR(64),
    failure_message   TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payment_attempts_payment_id ON payment_attempts (payment_id);

-- 3NF normalized: currency and gateway_type belong to payments, not duplicated here
CREATE TABLE refunds (
    id                 UUID PRIMARY KEY,
    payment_id         UUID NOT NULL REFERENCES payments (id),
    amount_minor       BIGINT NOT NULL CHECK (amount_minor > 0),
    external_refund_id VARCHAR(128),
    reason             VARCHAR(255),
    status             VARCHAR(32) NOT NULL,
    version            BIGINT NOT NULL DEFAULT 0,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_refunds_external_refund_id UNIQUE (external_refund_id)
);

CREATE INDEX idx_refunds_payment_id ON refunds (payment_id);

-- Business-only webhook audit & deduplication log (no raw vendor payload blob)
CREATE TABLE webhook_events (
    id                  UUID PRIMARY KEY,
    gateway_type        VARCHAR(32) NOT NULL,
    external_event_id   VARCHAR(128) NOT NULL,
    event_type          VARCHAR(64) NOT NULL,
    external_order_id   VARCHAR(128),
    external_payment_id VARCHAR(128),
    external_refund_id  VARCHAR(128),
    status              VARCHAR(32) NOT NULL,
    received_at         TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    processed_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_webhook_gateway_event UNIQUE (gateway_type, external_event_id)
);

CREATE INDEX idx_webhook_events_status ON webhook_events (status);

-- Strict UUID PK with unique business key idempotency_key
CREATE TABLE idempotency_keys (
    id              UUID PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL,
    request_hash    VARCHAR(64) NOT NULL,
    response_status INT,
    response_body   JSONB,
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_idempotency_key UNIQUE (idempotency_key)
);

CREATE INDEX idx_idempotency_keys_expires_at ON idempotency_keys (expires_at);

CREATE TABLE outbox_events (
    id             UUID PRIMARY KEY,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id   UUID NOT NULL,
    event_type     VARCHAR(64) NOT NULL,
    payload        JSONB NOT NULL,
    status         VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    published_at   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_outbox_events_status_created ON outbox_events (status, created_at);

-- Seed default runtime routing configuration with deterministic UUIDs
INSERT INTO gateway_configs (id, gateway_type, enabled, priority)
VALUES
    ('11111111-1111-1111-1111-111111111111', 'RAZORPAY', TRUE, 10),
    ('22222222-2222-2222-2222-222222222222', 'STRIPE', TRUE, 20)
ON CONFLICT (gateway_type) DO NOTHING;

INSERT INTO gateway_supported_currencies (id, gateway_config_id, currency_code)
VALUES
    ('11111111-1111-1111-1111-000000000001', '11111111-1111-1111-1111-111111111111', 'INR'),
    ('22222222-2222-2222-2222-000000000001', '22222222-2222-2222-2222-222222222222', 'USD'),
    ('22222222-2222-2222-2222-000000000002', '22222222-2222-2222-2222-222222222222', 'EUR'),
    ('22222222-2222-2222-2222-000000000003', '22222222-2222-2222-2222-222222222222', 'GBP'),
    ('22222222-2222-2222-2222-000000000004', '22222222-2222-2222-2222-222222222222', 'INR')
ON CONFLICT (gateway_config_id, currency_code) DO NOTHING;
