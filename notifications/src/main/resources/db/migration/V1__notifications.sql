CREATE TABLE credit_notification (
    event_id UUID PRIMARY KEY,
    client_id TEXT NOT NULL,
    reference UUID NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('ACCEPTED', 'REJECTED')),
    reason TEXT NOT NULL,
    decided_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX credit_notification_client_date ON credit_notification (client_id, decided_at DESC);
