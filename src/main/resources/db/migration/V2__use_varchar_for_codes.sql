-- Align fixed-width CHAR columns (PostgreSQL bpchar) with Hibernate VARCHAR validation.
ALTER TABLE gateway_supported_currencies
    ALTER COLUMN currency_code TYPE VARCHAR(3);

ALTER TABLE payments
    ALTER COLUMN currency TYPE VARCHAR(3),
    ALTER COLUMN country TYPE VARCHAR(2);
