ALTER TABLE credit_request
    ADD COLUMN credit_type varchar(16) NOT NULL DEFAULT 'PERSONAL',
    ADD CONSTRAINT credit_request_type_check CHECK (credit_type IN ('PERSONAL', 'AUTO', 'MORTGAGE', 'BUSINESS'));
