-- dLocal Technical Challenge - MySQL 5.7 Schema & Seed Data
-- Uses InnoDB + utf8mb4 + BINARY(16) big-endian UUIDv7 for clustered index efficiency

CREATE DATABASE IF NOT EXISTS merchant_db
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE DATABASE IF NOT EXISTS payment_db
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

GRANT ALL PRIVILEGES ON merchant_db.* TO 'dlocal'@'%';
GRANT ALL PRIVILEGES ON payment_db.* TO 'dlocal'@'%';
FLUSH PRIVILEGES;

CREATE TABLE IF NOT EXISTS merchant_db.merchants (
    id         VARCHAR(64)  NOT NULL,
    name       VARCHAR(255) NOT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO merchant_db.merchants (id, name) VALUES
    ('merchant-1', 'Demo Merchant One'),
    ('merchant-2', 'Demo Merchant Two'),
    ('merchant-3', 'Demo Merchant Three');

CREATE TABLE IF NOT EXISTS payment_db.transactions (
    id             BINARY(16)     NOT NULL COMMENT 'RFC 9562 UUIDv7 stored in big-endian binary order',
    merchant_id    VARCHAR(64)    NOT NULL,
    transaction_id VARCHAR(128)   NOT NULL,
    amount_usd     DECIMAL(19, 2) NOT NULL,
    status         VARCHAR(16)    NOT NULL,
    created_at     TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_merchant_transaction (merchant_id, transaction_id),
    INDEX idx_merchant_created_status (merchant_id, created_at, status, amount_usd),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
