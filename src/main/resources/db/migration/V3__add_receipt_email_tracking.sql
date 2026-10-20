
ALTER TABLE donations
    ADD COLUMN receipt_email_status VARCHAR(20) NOT NULL DEFAULT 'NOT_SENT';

ALTER TABLE donations
    ADD COLUMN receipt_email_sent_at TIMESTAMP NULL;
