CREATE TABLE credit_outbox (
    sequence BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id UUID NOT NULL UNIQUE,
    reference UUID NOT NULL,
    payload TEXT NOT NULL
);
