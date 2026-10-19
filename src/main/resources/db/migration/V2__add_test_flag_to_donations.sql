-- Existing donation records are treated as genuine, never as test records.
ALTER TABLE donations
    ADD COLUMN IF NOT EXISTS is_test BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_donations_is_test_created_at
    ON donations (is_test, created_at DESC);
