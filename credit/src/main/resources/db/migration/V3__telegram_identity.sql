CREATE TABLE telegram_link_code (
    client_id TEXT PRIMARY KEY,
    code UUID UNIQUE NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE telegram_identity (
    telegram_id BIGINT PRIMARY KEY CHECK (telegram_id > 0),
    client_id TEXT UNIQUE NOT NULL,
    linked_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
