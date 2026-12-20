CREATE TABLE credit_request (
    reference UUID PRIMARY KEY,
    client_id TEXT NOT NULL,
    channel TEXT NOT NULL CHECK (channel IN ('ANGULAR', 'TELEGRAM')),
    submission_id UUID NOT NULL,
    amount NUMERIC(14,2) NOT NULL CHECK (amount BETWEEN 1 AND 10000000),
    months INTEGER NOT NULL CHECK (months BETWEEN 1 AND 360),
    status TEXT NOT NULL CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED')),
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    decided_at TIMESTAMPTZ,
    advisor_id TEXT,
    reason TEXT,
    UNIQUE (client_id, channel, submission_id),
    CHECK (
        (status = 'PENDING' AND decided_at IS NULL AND advisor_id IS NULL AND reason IS NULL)
        OR (status IN ('ACCEPTED', 'REJECTED') AND decided_at IS NOT NULL
            AND advisor_id IS NOT NULL AND reason IS NOT NULL AND length(btrim(reason)) BETWEEN 1 AND 1000)
    )
);

CREATE INDEX credit_request_client_date ON credit_request (client_id, submitted_at DESC);
CREATE INDEX credit_request_date ON credit_request (submitted_at DESC);
